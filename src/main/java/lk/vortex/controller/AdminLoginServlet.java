package lk.vortex.controller;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.dto.SignInDTO;
import lk.vortex.entity.User;
import lk.vortex.entity.UserRole;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebServlet(name = "AdminLoginServlet", urlPatterns = {"/api/admin/login", "/api/admin/check"})
public class AdminLoginServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        SignInDTO dto;
        try {
            dto = gson.fromJson(req.getReader(), SignInDTO.class);
        } catch (Exception e) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid JSON payload")));
            return;
        }

        if (dto == null || dto.getEmail() == null || dto.getPassword() == null) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Email and password are required")));
            return;
        }

        String email = dto.getEmail().trim().toLowerCase();
        String password = dto.getPassword();

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.createQuery("FROM User WHERE email = :email AND password = :password", User.class)
                    .setParameter("email", email)
                    .setParameter("password", password)
                    .uniqueResult();

            if (user == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid administrator credentials")));
                return;
            }

            if (!user.isVerified()) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Account is not verified. Please verify your email.")));
                return;
            }

            UserRole role = user.getUserRole();
            if (role == null || (role.getId() != 1 && role.getId() != 2)) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Access denied: Insufficient administrative privileges")));
                return;
            }

            HttpSession httpSession = req.getSession(true);
            httpSession.setAttribute("user", user);
            httpSession.setAttribute("admin", user);

            Map<String, Object> userData = new HashMap<>();
            userData.put("id", user.getId());
            userData.put("firstName", user.getFirstName());
            userData.put("lastName", user.getLastName());
            userData.put("email", user.getEmail());
            userData.put("roleId", role.getId());
            userData.put("role", role.getRole());

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Admin authentication successful", userData)));
        } catch (Exception e) {
            System.err.println("Admin login error: " + e.getMessage());
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Admin login error: " + e.getMessage())));
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        JsonObject json = new JsonObject();
        HttpSession session = req.getSession(false);

        if (session != null && session.getAttribute("user") != null) {
            User user = (User) session.getAttribute("user");
            if (user.getUserRole() != null && (user.getUserRole().getId() == 1 || user.getUserRole().getId() == 2)) {
                json.addProperty("authenticated", true);
                json.addProperty("id", user.getId());
                json.addProperty("firstName", user.getFirstName());
                json.addProperty("lastName", user.getLastName());
                json.addProperty("email", user.getEmail());
                json.addProperty("roleId", user.getUserRole().getId());
                json.addProperty("role", user.getUserRole().getRole());
            } else {
                json.addProperty("authenticated", false);
            }
        } else {
            json.addProperty("authenticated", false);
        }

        resp.getWriter().write(gson.toJson(json));
    }
}
