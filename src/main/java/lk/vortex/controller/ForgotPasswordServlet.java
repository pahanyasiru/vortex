package lk.vortex.controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.entity.User;
import lk.vortex.util.HibernateUtil;
import lk.vortex.util.MailUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;

@WebServlet(name = "ForgotPasswordServlet", urlPatterns = {
        "/api/auth/forgot-password",
        "/api/forgot-password",
        "/api/auth/reset-password",
        "/api/reset-password"
})
public class ForgotPasswordServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        Map<String, Object> body;
        try {
            body = gson.fromJson(req.getReader(), Map.class);
        } catch (Exception e) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid JSON payload")));
            return;
        }

        if (body == null) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Payload is empty")));
            return;
        }

        String uri = req.getRequestURI();
        String action = body.get("action") != null ? String.valueOf(body.get("action")) : "";
        boolean isResetAction = uri.contains("reset") || "reset_password".equalsIgnoreCase(action);

        if (isResetAction) {
            handleResetPassword(body, resp);
        } else {
            handleForgotPassword(body, resp);
        }
    }

    private void handleForgotPassword(Map<String, Object> body, HttpServletResponse resp) throws IOException {
        String email = body.get("email") != null ? String.valueOf(body.get("email")).trim().toLowerCase() : "";
        if (email.isEmpty() || !email.contains("@")) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Valid email address is required")));
            return;
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.createQuery("FROM User WHERE LOWER(email) = :em", User.class)
                    .setParameter("em", email)
                    .uniqueResult();

            if (user == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "No account found matching this email address")));
                return;
            }

            String resetCode = String.valueOf((int) (Math.random() * 900000) + 100000);

            Transaction tx = session.beginTransaction();
            user.setVerificationCode(resetCode);
            user.setUpdatedAt(LocalDateTime.now());
            session.merge(user);
            tx.commit();

            MailUtil.sendPasswordResetEmail(user.getEmail(), user.getFirstName(), resetCode);

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "A 6-digit security key has been dispatched to your email")));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Unable to process password reset request: " + e.getMessage())));
        }
    }

    private void handleResetPassword(Map<String, Object> body, HttpServletResponse resp) throws IOException {
        String email = body.get("email") != null ? String.valueOf(body.get("email")).trim().toLowerCase() : "";
        String code = body.get("code") != null ? String.valueOf(body.get("code")).trim() : "";
        String newPassword = body.get("newPassword") != null ? String.valueOf(body.get("newPassword")).trim() : "";

        if (email.isEmpty() || code.isEmpty() || newPassword.isEmpty()) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Email, security code, and new password are required")));
            return;
        }

        if (newPassword.length() < 6) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Password must be at least 6 characters long")));
            return;
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.createQuery("FROM User WHERE LOWER(email) = :em", User.class)
                    .setParameter("em", email)
                    .uniqueResult();

            if (user == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Account not found")));
                return;
            }

            if (user.getVerificationCode() == null || !user.getVerificationCode().equals(code)) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid or expired security code")));
                return;
            }

            Transaction tx = session.beginTransaction();
            user.setPassword(newPassword);
            user.setVerificationCode(null);
            user.setUpdatedAt(LocalDateTime.now());
            session.merge(user);
            tx.commit();

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Password updated successfully. You may now sign in.")));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to update password: " + e.getMessage())));
        }
    }
}
