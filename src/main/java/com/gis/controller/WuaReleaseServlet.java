package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;

import com.gis.db.ReleaseDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** A WUA sees only its own release schedule and history (confirmed / closed cycles). Read-only. */
@WebServlet("/wua/releases")
public class WuaReleaseServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = WebUtil.requireRole(request, response, "wua");
        if (session == null) { return; }

        String wuaCode = (String) session.getAttribute("wuaCode");   // from the login, never from the URL

        try {
            request.setAttribute("rows", wuaCode == null ? java.util.List.of() : ReleaseDAO.wuaView(wuaCode));
            request.getRequestDispatcher("/WEB-INF/views/wua-releases.jsp").forward(request, response);

        } catch (SQLException e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load your release schedule.");
        }
    }
}