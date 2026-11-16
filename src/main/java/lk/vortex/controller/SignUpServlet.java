package lk.vortex.controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.dto.SignUpDTO;
import lk.vortex.entity.User;
import lk.vortex.entity.UserRole;
import lk.vortex.util.HibernateUtil;
import lk.vortex.util.MailUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.time.LocalDateTime;

@WebServlet(name = "SignUpServlet", urlPatterns = {"/api/signup", "/api/auth/signup", "/api/auth/register"})
public class SignUpServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        SignUpDTO dto;
        try {
            dto = gson.fromJson(req.getReader(), SignUpDTO.class);
        } catch (Exception e) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid JSON payload")));
            return;
        }

        if (dto == null) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Request payload is empty")));
            return;
        }

        if (dto.getFirstName() == null || dto.getFirstName().trim().isEmpty()) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "First name is required")));
            return;
        }

        if (dto.getLastName() == null || dto.getLastName().trim().isEmpty()) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Last name is required")));
            return;
        }

        if (dto.getEmail() == null || dto.getEmail().trim().isEmpty() || !dto.getEmail().contains("@")) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Valid email address is required")));
            return;
        }

        if (dto.getPassword() == null || dto.getPassword().trim().length() < 6) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Password must be at least 6 characters")));
            return;
        }

        String email = dto.getEmail().trim().toLowerCase();
        System.out.println("Processing sign-up request for: " + email);

        String contact = dto.getContact();
        if (contact != null) {
            contact = contact.replaceAll("[^0-9]", "");
            if (contact.length() > 10) {
                contact = contact.substring(contact.length() - 10);
            }
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User existingUser = session.createQuery("FROM User WHERE email = :email", User.class)
                    .setParameter("email", email)
                    .uniqueResult();

            if (existingUser != null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Email is already registered")));
                return;
            }

            String verificationCode = String.valueOf((int) (Math.random() * 900000) + 100000);

            User user = new User();
            user.setFirstName(dto.getFirstName().trim());
            user.setLastName(dto.getLastName().trim());
            user.setEmail(email);
            user.setContact(contact);
            user.setPassword(dto.getPassword());
            user.setVerificationCode(verificationCode);
            user.setVerified(false);
            user.setCreatedAt(LocalDateTime.now());
            UserRole normalRole = session.get(UserRole.class, 3);
            if (normalRole == null) {
                normalRole = session.createQuery("FROM UserRole WHERE id = 3", UserRole.class).uniqueResult();
            }
            user.setUserRole(normalRole);

            Transaction tx = session.beginTransaction();
            session.persist(user);
            tx.commit();

            MailUtil.sendVerificationEmail(email, verificationCode);

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Verification code sent")));
        } catch (Exception e) {
            System.err.println("Sign-up error: " + e.getMessage());
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Sign-up failed: " + e.getMessage())));
        }
    }
}
