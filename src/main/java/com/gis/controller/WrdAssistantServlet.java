package com.gis.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.gis.extras.AssistantEngine;
import com.gis.extras.ExtrasDao;
import com.gis.extras.Json;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** WRD-only, read-only endpoints for the fixed database assistant. */
@WebServlet("/wrd/assistant/*")
public class WrdAssistantServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        handle(req, res, false);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        handle(req, res, true);
    }

    private void handle(HttpServletRequest req, HttpServletResponse res, boolean post) throws IOException {
        HttpSession session = WebUtil.requireRole(req, res, "wrd");
        if (session == null) return;
        req.setCharacterEncoding("UTF-8");
        res.setCharacterEncoding("UTF-8");
        res.setContentType("application/json;charset=UTF-8");
        res.setHeader("Cache-Control", "no-store");

        String endpoint = req.getPathInfo() == null ? "" : req.getPathInfo().replaceFirst("^/", "");
        if (post && !WebUtil.csrfOk(req, session)) {
            writeError(res, HttpServletResponse.SC_FORBIDDEN, "Your session token is out of date. Reload the page and try again.");
            return;
        }
        try {
            switch (endpoint) {
                case "token" -> {
                    if (post) { writeError(res, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "GET only"); return; }
                    res.getWriter().write(Json.of(Map.of("csrf", WebUtil.csrf(session))));
                }
                case "wuas" -> {
                    if (post) { writeError(res, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "GET only"); return; }
                    List<Object> rows = new ArrayList<>();
                    for (String[] wua : ExtrasDao.allWuas()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("code", wua[0]);
                        row.put("name", wua[1]);
                        rows.add(row);
                    }
                    res.getWriter().write(Json.of(rows));
                }
                case "query" -> {
                    if (!post) { writeError(res, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "POST only"); return; }
                    String question = WebUtil.str(req, "q");
                    if (question.length() > 300) question = question.substring(0, 300);
                    AssistantEngine.Answer answer = AssistantEngine.ask(question, new ExtrasDao.AssistantDao());
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("ok", answer.ok);
                    result.put("handled", answer.handled);
                    result.put("text", answer.text);
                    result.put("columns", answer.columns);
                    result.put("rows", answer.rows);
                    result.put("used", answer.used);
                    res.getWriter().write(Json.of(result));
                }
                default -> writeError(res, HttpServletResponse.SC_NOT_FOUND, "Unknown request");
            }
        } catch (Exception e) {
            log("Assistant database lookup failed", e);
            writeError(res, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "The requested records could not be read right now. Please try again later.");
        }
    }

    private static void writeError(HttpServletResponse res, int status, String message) throws IOException {
        res.setStatus(status);
        res.getWriter().write(Json.of(Map.of("error", message)));
    }
}
