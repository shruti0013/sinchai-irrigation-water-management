package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import com.gis.db.DuplicateEntitlementException;
import com.gis.db.WaterEntitlementDAO;
import com.gis.model.WaterEntitlement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/wrd/entitlements")
public class WrdEntitlementServlet extends HttpServlet {

    /*
     * GET
     *
     * Normal:
     * /wrd/entitlements
     * -> show all entitlement records
     *
     * Edit:
     * /wrd/entitlements?edit=5
     * -> load entitlement ID 5 into the form
     */
    @Override
    protected void doGet(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        // Only logged-in WRD users can access this module.
        if (session == null ||
            session.getAttribute("username") == null ||
            !"wrd".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {

            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        request.setAttribute("csrf", WebUtil.csrf(session));

        try {

            /*
             * If an edit ID is supplied, retrieve that entitlement
             * and send it to the JSP.
             */
            String editParam = request.getParameter("edit");

            if (editParam != null && !editParam.trim().isEmpty()) {

                try {

                    int editId = Integer.parseInt(editParam);

                    WaterEntitlement editEntitlement =
                            WaterEntitlementDAO.getById(editId);

                    if (editEntitlement == null) {

                        request.setAttribute(
                                "error",
                                "The selected entitlement was not found."
                        );

                    } else {

                        request.setAttribute(
                                "editEntitlement",
                                editEntitlement
                        );
                    }

                } catch (NumberFormatException e) {

                    request.setAttribute(
                            "error",
                            "Invalid entitlement ID."
                    );
                }
            }

            /*
             * Always load the complete entitlement list.
             */
            List<WaterEntitlement> entitlements =
                    WaterEntitlementDAO.getAllEntitlements();

            request.setAttribute(
                    "entitlements",
                    entitlements
            );

            // WUA dropdown for the Add form
            request.setAttribute(
                    "wuaOptions",
                    WaterEntitlementDAO.getWuaOptions()
            );

            /*
             * Forward to the same WRD entitlement page.
             */
            request.getRequestDispatcher(
                    "/wrd-entitlements.jsp"
            ).forward(request, response);

        } catch (SQLException e) {

            getServletContext().log(
                    "Unable to load water entitlements.",
                    e
            );

            request.setAttribute(
                    "error",
                    "Unable to load water entitlements."
            );

            request.getRequestDispatcher(
                    "/wrd-entitlements.jsp"
            ).forward(request, response);
        }
    }


    /*
     * POST
     *
     * If entitlementId is empty:
     *     ADD a new entitlement
     *
     * If entitlementId is supplied:
     *     UPDATE an existing entitlement
     */
    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        // Only logged-in WRD users can modify entitlements.
        if (session == null ||
            session.getAttribute("username") == null ||
            !"wrd".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {

            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        request.setCharacterEncoding("UTF-8");

        if (!WebUtil.csrfOrReject(request, response, session)) { return; }

        try {

            String entitlementIdParam = request.getParameter("entitlementId");

            // All field rules (required, season, year range, number format, limits) live in one place.
            EntitlementInput.Result in = EntitlementInput.read(request::getParameter);

            if (in.error != null) {
                request.setAttribute("error", in.error);
                doGet(request, response);
                return;
            }

            WaterEntitlement entitlement = in.value;

            if (WebUtil.isRapidDuplicate(session, "entitlement|" + entitlementIdParam + "|" + entitlement.getWuaCode()
                    + "|" + entitlement.getSeason() + "|" + entitlement.getSeasonYear()
                    + "|" + entitlement.getEntitlementMcm() + "|" + entitlement.isActive())) {
                // double click: the first click already did the work
                response.sendRedirect(request.getContextPath() + "/wrd/entitlements");
                return;
            }

            // EDIT EXISTING ENTITLEMENT
            if (entitlementIdParam != null && !entitlementIdParam.trim().isEmpty()) {

                entitlement.setEntitlementId(Integer.parseInt(entitlementIdParam.trim()));
                WaterEntitlementDAO.updateEntitlement(entitlement);

                response.sendRedirect(request.getContextPath() + "/wrd/entitlements?success=updated");
                return;
            }

            // ADD NEW ENTITLEMENT
            WaterEntitlementDAO.addEntitlement(entitlement);

            response.sendRedirect(request.getContextPath() + "/wrd/entitlements?success=added");

        } catch (com.gis.db.RequestRuleException e) {

            request.setAttribute("error", e.getMessage());
            doGet(request, response);

        } catch (NumberFormatException e) {

            request.setAttribute("error", "The record number is not valid. Reload the page and try again.");
            doGet(request, response);

        } catch (DuplicateEntitlementException e) {

            // Same WUA + season + year already exists (unique constraint).
            request.setAttribute(
                    "error",
                    "An entitlement already exists for this WUA, season and year."
            );

            doGet(request, response);

        } catch (SQLException e) {

            getServletContext().log(
                    "Unable to save water entitlement.",
                    e
            );

            request.setAttribute(
                    "error",
                    "Unable to save the entitlement."
            );

            doGet(request, response);
        }
    }
}