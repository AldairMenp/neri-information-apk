package com.example.sudoku;

import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class SudokuApi {
    private static final String ENDPOINT = "https://you-do-sudoku-api.vercel.app/api";
    static SudokuGame generate(String key, String difficulty) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(15000); c.setReadTimeout(20000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("x-api-key", key);
            c.setDoOutput(true);
            JSONObject body = new JSONObject();
            body.put("difficulty", difficulty); body.put("solution", true); body.put("array", false);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
            int status = c.getResponseCode();
            if (status < 200 || status >= 300) throw new Exception("La API respondió HTTP " + status);
            ByteArrayOutputStream result = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buffer = new byte[4096]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (result.size() + n > 65536) throw new Exception("Respuesta demasiado grande");
                    result.write(buffer, 0, n);
                }
            }
            return SudokuGame.fromApi(new JSONObject(result.toString("UTF-8")), difficulty);
        } finally { c.disconnect(); }
    }
}
