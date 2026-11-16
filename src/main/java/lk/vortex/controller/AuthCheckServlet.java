package lk.vortex.controller;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lk.vortex.entity.User;

import java.io.IOException;

@WebServlet(name = "AuthCheckServlet", urlPatterns = {"/api/auth/check", "/api/check-auth"})
public class AuthCheckServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        JsonObject json = new JsonObject();
        HttpSession session = req.getSession(false);

        if (session != null && session.getAttribute("user") != null) {
            User user = (User) session.getAttribute("user");
            json.addProperty("loggedIn", true);
            json.addProperty("id", user.getId());
            json.addProperty("firstName", user.getFirstName());
            json.addProperty("lastName", user.getLastName());
            json.addProperty("email", user.getEmail());
            json.addProperty("contact", user.getContact() != null ? user.getContact() : "");
            if (user.getUserRole() != null) {
                json.addProperty("roleId", user.getUserRole().getId());
                json.addProperty("role", user.getUserRole().getRole());
            }
            System.out.println("Auth check: active session for " + user.getEmail());
        } else {
            json.addProperty("loggedIn", false);
            System.out.println("Auth check: no active session");
        }

        resp.getWriter().write(gson.toJson(json));
    }
}
