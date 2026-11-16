package lk.vortex.controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.dto.SignInDTO;
import lk.vortex.entity.User;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebServlet(name = "SignInServlet", urlPatterns = {"/api/login", "/api/auth/login", "/api/signin"})
public class SignInServlet extends HttpServlet {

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
        System.out.println("Processing login request for: " + email);

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.createQuery("FROM User WHERE email = :email AND password = :password", User.class)
                    .setParameter("email", email)
                    .setParameter("password", password)
                    .uniqueResult();

            if (user == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid email or password")));
                return;
            }

            if (!user.isVerified()) {
                Map<String, Object> data = new HashMap<>();
                data.put("unverified", true);
                data.put("email", user.getEmail());
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Account is not verified. Please verify your email.", data)));
                return;
            }

            HttpSession httpSession = req.getSession(true);
            httpSession.setAttribute("user", user);

            if (dto.isRememberMe()) {
                httpSession.setMaxInactiveInterval(30 * 24 * 60 * 60);
                jakarta.servlet.http.Cookie rememberCookie = new jakarta.servlet.http.Cookie("vortex_remember_email", user.getEmail());
                rememberCookie.setMaxAge(30 * 24 * 60 * 60);
                rememberCookie.setPath("/");
                rememberCookie.setHttpOnly(false);
                resp.addCookie(rememberCookie);
            } else {
                jakarta.servlet.http.Cookie rememberCookie = new jakarta.servlet.http.Cookie("vortex_remember_email", "");
                rememberCookie.setMaxAge(0);
                rememberCookie.setPath("/");
                resp.addCookie(rememberCookie);
            }

            Map<String, Object> userData = new HashMap<>();
            userData.put("id", user.getId());
            userData.put("firstName", user.getFirstName());
            userData.put("lastName", user.getLastName());
            userData.put("email", user.getEmail());
            if (user.getUserRole() != null) {
                userData.put("roleId", user.getUserRole().getId());
                userData.put("role", user.getUserRole().getRole());
            }

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Authentication successful", userData)));
        } catch (Exception e) {
            System.err.println("Login error: " + e.getMessage());
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Login error: " + e.getMessage())));
        }
    }
}
