<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, com.gis.db.UserAdminDAO.UserRow" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "users";

    @SuppressWarnings("unchecked") List<UserRow> users = (List<UserRow>) request.getAttribute("users");
    String csrf = (String) request.getAttribute("csrf");
    String flashOk = (String) request.getAttribute("flashOk");
    String flashErr = (String) request.getAttribute("flashErr");
    String[] creds = (String[]) request.getAttribute("flashCreds");

    int nAdmin = 0, nWrd = 0, nWua = 0, nOff = 0;
    for (UserRow u : users) {
        if ("admin".equalsIgnoreCase(u.getRole())) nAdmin++;
        else if ("wrd".equalsIgnoreCase(u.getRole())) nWrd++;
        else if ("wua".equalsIgnoreCase(u.getRole())) nWua++;
        if (!u.isActive()) nOff++;
    }
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Users | Admin | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/role-workspace.css?v=2">
</head>
<body data-portal-workspace class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/admin-header.jspf" %>

<main class="ent-main">

  <section class="ent-head">
    <div>
      <span class="eyebrow">Administration</span>
      <h1>User management</h1>
      
    </div>
  </section>

  <% if (flashOk != null) { %><div class="ent-alert ok" role="status"><%= h(flashOk) %></div><% } %>
  <% if (flashErr != null) { %><div class="ent-alert err" role="alert"><%= h(flashErr) %></div><% } %>

  <% if (creds != null) { %>
  <div class="adm-creds" role="status">
    <div><b>Username</b><code><%= h(creds[0]) %></code></div>
    <div><b>Password</b><code><%= h(creds[1]) %></code></div>
    <p>Shown <strong>once</strong>. Note it down and hand it to the user now &ndash; passwords are stored encrypted and cannot be viewed again (you can always reset it).</p>
    <button type="button" class="btn btn-ghost btn-sm" id="copyCreds"
            data-text="Username: <%= h(creds[0]) %>&#10;Password: <%= h(creds[1]) %>">Copy</button>
  </div>
  <% } %>

<!-- CREATE -->
  <dialog class="adm-dialog" id="addUserDialog" aria-labelledby="addUserTitle">
    <h2 id="addUserTitle">Add user</h2>
    <p class="sub">Choose a role and enter a username and password. Leave the password blank to generate one automatically.</p>

    <form method="post" action="<%= ctx %>/admin/users" autocomplete="off">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>">
      <input type="hidden" name="action" value="create">
      <div class="ent-grid">

        <div class="ent-field">
          <label for="role">Role <i>*</i></label>
          <select id="role" name="role" required>
            <option value="wua">WUA (Water Users Association)</option>
            <option value="wrd">WRD (Water Resources Department)</option>
            <option value="admin">Admin</option>
          </select>
        </div>

        <div class="ent-field">
          <label for="username">Username <i>*</i></label>
          <input class="ent-input" id="username" name="username" required minlength="3" maxlength="32"
                 pattern="[A-Za-z0-9._-]{3,32}" placeholder="e.g. wua09 or wrd01">
        </div>

        <div class="ent-field">
          <label for="password">Password <span style="font-weight:400">(optional)</span></label>
          <input class="ent-input" id="password" name="password" type="password" autocomplete="new-password" minlength="8" placeholder="Blank = auto-generate">
        </div>

      </div>
      <div class="ent-actions"><button type="button" class="btn btn-ghost" id="cancelAddUser">Cancel</button>
        <button type="submit" class="btn btn-primary">Create account <span aria-hidden="true">&rarr;</span></button>
      </div>
    </form>
  </dialog>

  <!-- LIST -->
  <section class="ent-card">
    <div class="ent-toolbar" data-filter="#userTable"><button type="button" class="btn btn-primary" id="addUserButton">+ Add user</button>
      <input type="search" class="js-q" placeholder="Search username or WUA" autocomplete="off">
      <select class="js-cat" aria-label="Role">
        <option value="">All roles</option><option value="admin">Admin</option><option value="wrd">WRD</option><option value="wua">WUA</option>
      </select>
    </div>
    <p class="ent-count" data-count-for="#userTable"></p>

    <div class="ent-tablewrap">
      <table data-portal-records class="ent-table" id="userTable">
        <thead>
          <tr><th>Username</th><th>Role</th><th>WUA</th><th>Status</th><th style="text-align:right">Actions</th></tr>
        </thead>
        <tbody>
        <% for (UserRow u : users) {
             boolean me = u.getUsername().equals(username);
             String r = u.getRole() == null ? "" : u.getRole().toLowerCase(); %>
          <tr class="<%= u.isActive() ? "" : "is-off" %>"
              data-search="<%= h((u.getUsername() + " " + (u.getWuaCode() == null ? "" : u.getWuaCode()) + " " + (u.getWuaName() == null ? "" : u.getWuaName())).toLowerCase()) %>"
              data-cat="<%= h(r) %>">
            <td><strong><%= h(u.getUsername()) %></strong> <% if (me) { %><span class="adm-you">(you)</span><% } %></td>
            <td><span class="badge r-<%= h(r) %>"><%= h(r.toUpperCase()) %></span></td>
            <td><% if (u.getWuaCode() != null) { %><%= h(u.getWuaName()) %> <span class="code">(<%= h(u.getWuaCode()) %>)</span><% } else { %><span class="muted">&mdash;</span><% } %></td>
            <td><span class="badge <%= u.isActive() ? "ok" : "s-off" %>"><%= u.isActive() ? "Active" : "Disabled" %></span></td>
            <td>
              <div class="adm-actions">
                <button type="button" class="btn btn-ghost btn-sm" data-reset="<%= h(u.getUsername()) %>" title="Reset password" aria-label="Reset password">&#128273;</button>
                <% if (!me) { %>
                <form method="post" action="<%= ctx %>/admin/users"
                      <% if (u.isActive()) { %>data-confirm="Disable <%= h(u.getUsername()) %>? They will not be able to sign in."<% } %>>
                  <input type="hidden" name="csrf" value="<%= h(csrf) %>">
                  <input type="hidden" name="action" value="toggle">
                  <input type="hidden" name="username" value="<%= h(u.getUsername()) %>">
                  <input type="hidden" name="active" value="<%= u.isActive() ? "false" : "true" %>">
                  <button type="submit" class="btn btn-ghost btn-sm" title="<%= u.isActive() ? "Disable" : "Enable" %>" aria-label="<%= u.isActive() ? "Disable" : "Enable" %>"><%= u.isActive() ? "&#8856;" : "&#10003;" %></button>
                </form>
                <form method="post" action="<%= ctx %>/admin/users"
                      data-account-delete="<%= h(u.getUsername()) %>">
                  <input type="hidden" name="csrf" value="<%= h(csrf) %>">
                  <input type="hidden" name="action" value="delete">
                  <input type="hidden" name="username" value="<%= h(u.getUsername()) %>">
                  <button type="submit" class="btn btn-danger btn-sm" title="Delete" aria-label="Delete">&#128465;</button>
                </form>
                <% } %>
              </div>
            </td>
          </tr>
        <% } %>
        </tbody>
      </table>
    </div>
  </section>

</main>
<dialog id="deleteUserDialog" class="adm-dialog" aria-labelledby="deleteUserTitle">
  <h2 id="deleteUserTitle">Delete user?</h2>
  <p>This removes the login. Existing water records stay in the system.</p>
  <form method="dialog" class="ent-actions">
    <button class="btn btn-ghost" value="cancel" autofocus>Cancel</button>
    <button class="btn btn-danger" value="delete">Delete user</button>
  </form>
</dialog>

<dialog id="resetDlg" class="adm-dialog">
  <form method="post" action="<%= ctx %>/admin/users" autocomplete="off">
    <input type="hidden" name="csrf" value="<%= h(csrf) %>">
    <input type="hidden" name="action" value="reset">
    <input type="hidden" name="username" id="resetUser">
    <h3>Reset password for <b id="resetName"></b></h3>
    <div class="ent-field">
      <label for="resetPw">New password <span style="font-weight:400">(blank = auto-generate)</span></label>
      <input class="ent-input" id="resetPw" name="password" type="text" minlength="8">
    </div>
    <div class="ent-actions" style="margin-top:16px">
      <button type="submit" class="btn btn-primary btn-sm">Reset password</button>
      <button type="button" class="btn btn-ghost btn-sm" data-close>Cancel</button>
    </div>
  </form>
</dialog>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/admin.js"></script>
<script>
    const deleteUser = document.getElementById('deleteUserDialog');
    let deleteForm;
    document.querySelectorAll('form[data-account-delete]').forEach(form => {
      form.addEventListener('submit', event => {
        event.preventDefault();
        deleteForm = form;
        deleteUser.returnValue = 'cancel';
        document.getElementById('deleteUserTitle').textContent = 'Delete user ' + form.dataset.accountDelete + '?';
        deleteUser.showModal();
      });
    });
    deleteUser.addEventListener('close', () => {
      if (deleteUser.returnValue === 'delete' && deleteForm) HTMLFormElement.prototype.submit.call(deleteForm);
      deleteForm = null;
    });
    const addUser = document.getElementById('addUserDialog');
    document.getElementById('addUserButton').addEventListener('click', () => addUser.showModal());
    document.getElementById('cancelAddUser').addEventListener('click', () => addUser.close());
  </script>
</body>
</html>
