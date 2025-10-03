package com.demo.sorteos;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/** Cliente SOAP para llamadas de administración (CrearSorteo, ResetDemo). */
public class SoapAdmin {

    private static final String SOAP_URL = "http://localhost:8080/soap/sorteos";

    public static String crearSorteo(String id, String clienteId, String fechaISO, double monto, String participantesCSV) throws Exception {
        String body = ""
                + "<ns:CrearSorteo xmlns:ns=\"http://miempresa.com/sorteos\">"
                +   "<arg0>" + esc(id) + "</arg0>"
                +   "<arg1>" + esc(clienteId) + "</arg1>"
                +   "<arg2>" + esc(fechaISO) + "</arg2>"
                +   "<arg3>" + monto + "</arg3>"
                +   "<arg4>" + esc(participantesCSV) + "</arg4>"
                + "</ns:CrearSorteo>";
        String xml = env(body);
        String resp = post(xml, "CrearSorteo");
        return extraerReturn(resp, "SIN_RESPUESTA");
    }

    public static String resetDemo() throws Exception {
        String body = "<ns:ResetDemo xmlns:ns=\"http://miempresa.com/sorteos\"/>";
        String xml = env(body);
        String resp = post(xml, "ResetDemo");
        return extraerReturn(resp, "SIN_RESPUESTA");
    }

    // ===== helpers =====

    private static String env(String inner) {
        return "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">"
                + "<soapenv:Header/><soapenv:Body>" + inner + "</soapenv:Body></soapenv:Envelope>";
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

    private static String extraerReturn(String resp, String defecto) {
        for (String line : resp.split("\n")) {
            String t = line.trim();
            if (t.startsWith("<return>") && t.endsWith("</return>")) {
                return t.replace("<return>", "").replace("</return>", "").trim();
            }
        }
        return defecto;
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }
}
