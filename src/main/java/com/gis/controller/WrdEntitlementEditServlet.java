package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;

import com.gis.db.DuplicateEntitlementException;
import com.gis.db.WaterEntitlementDAO;
import com.gis.model.WaterEntitlement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/wrd/entitlements/edit")
public class WrdEntitlementEditServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("username") == null ||
            !"wrd".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {

            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        try {

            String idParam = request.getParameter("id");

            if (idParam == null || idParam.trim().isEmpty()) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            int id = Integer.parseInt(idParam);

            WaterEntitlement entitlement =
                    WaterEntitlementDAO.getById(id);

            if (entitlement == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            request.setAttribute("entitlement", entitlement);
            WebUtil.loadFlash(request, session);

            request.getRequestDispatcher(
                    "/wrd-entitlement-edit.jsp"
            ).forward(request, response);

        } catch (NumberFormatException e) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST
            );

        } catch (SQLException e) {

            e.printStackTrace();

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );
        }
    }


    @Override
    protected void doPost(HttpServletRequest request,
                           HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("username") == null ||
            !"wrd".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {

            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        request.setCharacterEncoding("UTF-8");

        if (!WebUtil.csrfOrReject(request, response, session)) { return; }

        String idText = String.valueOf(request.getParameter("entitlementId"));
        String back = request.getContextPath() + "/wrd/entitlements/edit?id="
                + java.net.URLEncoder.encode(idText, "UTF-8");

        try {

            int id = Integer.parseInt(idText.trim());

            EntitlementInput.Result in = EntitlementInput.read(request::getParameter);

            if (in.error != null) {
                // Same validation as the Add form; the message is shown on the edit page.
                WebUtil.err(session, in.error);
                response.sendRedirect(back);
                return;
            }

            WaterEntitlement entitlement = in.value;
            entitlement.setEntitlementId(id);

            if (WebUtil.isRapidDuplicate(session, "entitlement-edit|" + id + "|" + entitlement.getWuaCode()
                    + "|" + entitlement.getSeason() + "|" + entitlement.getSeasonYear()
                    + "|" + entitlement.getEntitlementMcm() + "|" + entitlement.isActive())) {
                response.sendRedirect(request.getContextPath() + "/wrd/entitlements?success=updated");
                return;
            }

            WaterEntitlementDAO.updateEntitlement(entitlement);

            response.sendRedirect(
                    request.getContextPath()
                    + "/wrd/entitlements?success=updated"
            );

        } catch (com.gis.db.RequestRuleException e) {

            WebUtil.err(session, e.getMessage());
            response.sendRedirect(back);

        } catch (NumberFormatException e) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST
            );

        } catch (DuplicateEntitlementException e) {

            // Back to the edit form with a readable message
            response.sendRedirect(
                    request.getContextPath()
                    + "/wrd/entitlements/edit?id="
                    + java.net.URLEncoder.encode(
                            String.valueOf(request.getParameter("entitlementId")), "UTF-8")
                    + "&error=duplicate"
            );

        } catch (SQLException e) {

            e.printStackTrace();

            response.sendRedirect(
                    request.getContextPath()
                    + "/wrd/entitlements/edit?id="
                    + java.net.URLEncoder.encode(
                            String.valueOf(request.getParameter("entitlementId")), "UTF-8")
                    + "&error=save"
            );
        }
    }
}