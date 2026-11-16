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
import lk.vortex.entity.User;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@WebServlet(name = "VerifyCodeServlet", urlPatterns = {"/api/auth/verify", "/api/verify"})
public class VerifyCodeServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        JsonObject body;
        try {
            body = gson.fromJson(req.getReader(), JsonObject.class);
        } catch (Exception e) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid JSON payload")));
            return;
        }

        if (body == null || !body.has("email") || !body.has("code")) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Email and verification code are required")));
            return;
        }

        String email = body.get("email").getAsString().trim().toLowerCase();
        String code = body.get("code").getAsString().trim();
        System.out.println("Processing verification for: " + email + ", code: " + code);

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.createQuery("FROM User WHERE email = :email", User.class)
                    .setParameter("email", email)
                    .uniqueResult();

            if (user == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Account not found")));
                return;
            }

            if (user.isVerified()) {
                HttpSession httpSession = req.getSession(true);
                httpSession.setAttribute("user", user);

                Map<String, Object> userData = new HashMap<>();
                userData.put("firstName", user.getFirstName());
                userData.put("lastName", user.getLastName());
                userData.put("email", user.getEmail());
                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Account is already verified", userData)));
                return;
            }

            if (user.getVerificationCode() != null && user.getVerificationCode().equals(code)) {
                Transaction tx = session.beginTransaction();
                user.setVerified(true);
                user.setVerificationCode(null);
                user.setUpdatedAt(LocalDateTime.now());
                session.merge(user);
                tx.commit();

                HttpSession httpSession = req.getSession(true);
                httpSession.setAttribute("user", user);

                Map<String, Object> userData = new HashMap<>();
                userData.put("firstName", user.getFirstName());
                userData.put("lastName", user.getLastName());
                userData.put("email", user.getEmail());

                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Account verified successfully", userData)));
            } else {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid verification code")));
            }
        } catch (Exception e) {
            System.err.println("Verification error: " + e.getMessage());
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Verification error: " + e.getMessage())));
        }
    }
}
