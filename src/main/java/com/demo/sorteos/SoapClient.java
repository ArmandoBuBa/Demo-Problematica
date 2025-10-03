package com.demo.sorteos;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Cliente SOAP mínimo (uso interno del ContadorUI).
 * Expone métodos estáticos:
 *    - listar(yyyyMMdd) : List<String>
 *    - ejecutar(id)     : String
 */
public class SoapClient {

    private static final String SOAP_URL = "http://localhost:8080/soap/sorteos";

    /** Llama al método SOAP ListarSorteosProximos(yyyy-MM-dd) y devuelve las líneas <return>...</return> */
    public static List<String> listar(String yyyyMMdd) throws Exception {
        String body = ""
                + "<ns:ListarSorteosProximos xmlns:ns=\"http://miempresa.com/sorteos\">"
                +   "<arg0>" + escape(yyyyMMdd) + "</arg0>"
                + "</ns:ListarSorteosProximos>";
        String xml = envelope(body);
        String resp = post(xml, "ListarSorteosProximos");

        // Parseo simple: cada línea <return>...</return>
        List<String> out = new ArrayList<>();
        for (String line : resp.split("\n")) {
            String t = line.trim();
            if (t.startsWith("<return>") && t.endsWith("</return>")) {
                out.add(t.replace("<return>", "").replace("</return>", "").trim());
            }
        }
        return out;
    }

    /** Llama al método SOAP EjecutarSorteo(id) y devuelve el <return>... */
    public static String ejecutar(String id) throws Exception {
        String body = ""
                + "<ns:EjecutarSorteo xmlns:ns=\"http://miempresa.com/sorteos\">"
                +   "<arg0>" + escape(id) + "</arg0>"
                + "</ns:EjecutarSorteo>";
        String xml = envelope(body);
        String resp = post(xml, "EjecutarSorteo");

        for (String line : resp.split("\n")) {
            String t = line.trim();
            if (t.startsWith("<return>") && t.endsWith("</return>")) {
                return t.replace("<return>", "").replace("</return>", "").trim();
            }
        }
        return "SIN_RESPUESTA";
    }

    // ===== helpers SOAP =====

    private static String envelope(String inner) {
        return ""
        + "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">"
        + "  <soapenv:Header/>"
        + "  <soapenv:Body>"
        +       inner
        + "  </soapenv:Body>"
        + "</soapenv:Envelope>";
    }

    private static String post(String xml, String action) throws Exception {
        URL url = new URL(SOAP_URL);
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setRequestMethod("POST");
        con.setDoOutput(true);
        con.setRequestProperty("Content-Type", "text/xml; charset=utf-8");
        con.setRequestProperty("SOAPAction", "\"" + action + "\"");

        try (OutputStream os = con.getOutputStream()) {
            os.write(xml.getBytes(StandardCharsets.UTF_8));
        }

        try (Scanner sc = new Scanner(con.getInputStream(), StandardCharsets.UTF_8).useDelimiter("\\A")) {
            return sc.hasNext() ? sc.next() : "";
        }
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
