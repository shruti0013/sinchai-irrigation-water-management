package com.gis.controller;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** The "Insights" page for WRD: assistant, forecast, scenarios, optimiser, risk flags, reports and audit. One page, filled from the JSON API. */
@WebServlet("/wrd/insights")
public class InsightsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }
        String page = WebUtil.str(request, "page");
        request.setAttribute("insightsPage", page.isEmpty() ? "assistant" : page);
        request.setAttribute("csrf", WebUtil.csrf(session));
        request.getRequestDispatcher("/WEB-INF/views/wrd-insights.jsp").forward(request, response);
    }
}
