package com.smartreader.app.translation;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Traduccion real por internet (solo cuando el usuario la confirma). El resultado se guarda en la base
 * local para leerlo despues sin conexion. Android 4.x trae TLS 1.2 desactivado: se activa aqui.
 */
public final class OnlineTranslator {

    private static final int CHUNK = 1800;
    private static final String ENDPOINT = "https://translate.googleapis.com/translate_a/single";

    private volatile boolean cancelled;

    public void cancel() {
        cancelled = true;
    }

    /** @param from "auto" o codigo de 2 letras; to codigo de 2 letras. */
    public String translate(String text, String from, String to) throws IOException {
        if (text.trim().length() == 0) {
            return text;
        }
        StringBuilder out = new StringBuilder();
        boolean first = true;
        for (String chunk : TextChunker.split(text, CHUNK)) {
            if (cancelled) {
                throw new IOException("cancelled");
            }
            String t = chunk.trim().length() == 0 ? chunk : request(chunk, from, to);
            if (!first) {
                out.append('\n');
            }
            out.append(TextChunker.restoreIndent(chunk, t));
            first = false;
        }
        return out.toString();
    }

    private String request(String chunk, String from, String to) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                String body = "q=" + URLEncoder.encode(chunk, "UTF-8");
                HttpURLConnection c = (HttpURLConnection) new URL(ENDPOINT + "?client=gtx&dt=t&sl=" + from
                        + "&tl=" + to).openConnection();
                if (c instanceof HttpsURLConnection) {
                    ((HttpsURLConnection) c).setSSLSocketFactory(new Tls12Factory());
                }
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                c.setRequestProperty("User-Agent", "Mozilla/5.0");
                OutputStream os = c.getOutputStream();
                os.write(body.getBytes("UTF-8"));
                os.close();
                if (c.getResponseCode() != 200) {
                    throw new IOException("HTTP " + c.getResponseCode());
                }
                String result = TranslationParser.parse(readAll(c.getInputStream()));
                c.disconnect();
                if (result == null) {
                    throw new IOException("bad response");
                }
                return result;
            } catch (IOException e) {
                last = e;
                try {
                    Thread.sleep(800L * (attempt + 1));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        throw last == null ? new IOException("failed") : last;
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            b.write(buf, 0, n);
        }
        in.close();
        return b.toString("UTF-8");
    }

    /** Activa TLS 1.1/1.2 en sockets de Android 4.1-4.4. */
    private static final class Tls12Factory extends SSLSocketFactory {
        private final SSLSocketFactory base;

        Tls12Factory() throws IOException {
            try {
                SSLContext ctx = SSLContext.getInstance("TLS");
                ctx.init(null, null, null);
                base = ctx.getSocketFactory();
            } catch (java.security.GeneralSecurityException e) {
                throw new IOException(e.getMessage());
            }
        }

        private static Socket fix(Socket s) {
            if (s instanceof SSLSocket) {
                try {
                    ((SSLSocket) s).setEnabledProtocols(new String[]{"TLSv1.2", "TLSv1.1", "TLSv1"});
                } catch (IllegalArgumentException ignored) {
                    // protocolo no disponible: se deja el predeterminado
                }
            }
            return s;
        }

        @Override public String[] getDefaultCipherSuites() { return base.getDefaultCipherSuites(); }
        @Override public String[] getSupportedCipherSuites() { return base.getSupportedCipherSuites(); }
        @Override public Socket createSocket(Socket s, String h, int p, boolean a) throws IOException {
            return fix(base.createSocket(s, h, p, a));
        }
        @Override public Socket createSocket(String h, int p) throws IOException { return fix(base.createSocket(h, p)); }
        @Override public Socket createSocket(String h, int p, InetAddress la, int lp) throws IOException {
            return fix(base.createSocket(h, p, la, lp));
        }
        @Override public Socket createSocket(InetAddress h, int p) throws IOException { return fix(base.createSocket(h, p)); }
        @Override public Socket createSocket(InetAddress h, int p, InetAddress la, int lp) throws IOException {
            return fix(base.createSocket(h, p, la, lp));
        }
    }

    /** Utilidad para pruebas y registros. */
    static int chunks(String text) {
        List<String> l = TextChunker.split(text, CHUNK);
        return l.size();
    }
}
