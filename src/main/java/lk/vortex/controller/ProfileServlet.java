package lk.vortex.controller;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.entity.Order;
import lk.vortex.entity.User;
import lk.vortex.entity.UserAddress;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@WebServlet(name = "ProfileServlet", urlPatterns = {"/api/profile", "/api/user/profile", "/api/user/address"})
public class ProfileServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        HttpSession httpSession = req.getSession(false);
        if (httpSession == null || httpSession.getAttribute("user") == null) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Unauthorized: Please sign in")));
            return;
        }

        User sessionUser = (User) httpSession.getAttribute("user");

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.get(User.class, sessionUser.getId());
            if (user == null) {
                resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "User not found")));
                return;
            }

            httpSession.setAttribute("user", user);

            List<UserAddress> addresses = session.createQuery(
                    "FROM UserAddress WHERE user.id = :userId", UserAddress.class)
                    .setParameter("userId", user.getId())
                    .list();

            List<Order> orders = session.createQuery(
                    "FROM Order WHERE user.id = :userId ORDER BY addedAt DESC", Order.class)
                    .setParameter("userId", user.getId())
                    .list();

            BigDecimal totalSpent = BigDecimal.ZERO;
            for (Order o : orders) {
                if (o.getTotalAmount() != null) {
                    totalSpent = totalSpent.add(o.getTotalAmount());
                }
            }

            DateTimeFormatter dtf = DateTimeFormatter.ofPattern("MMM yyyy");
            String memberSince = user.getCreatedAt() != null ? "Member Since " + user.getCreatedAt().format(dtf) : "Member Since Oct 2026";

            JsonObject root = new JsonObject();
            root.addProperty("status", true);

            JsonObject userJson = new JsonObject();
            userJson.addProperty("id", user.getId());
            userJson.addProperty("firstName", user.getFirstName());
            userJson.addProperty("lastName", user.getLastName());
            userJson.addProperty("email", user.getEmail());
            userJson.addProperty("contact", user.getContact() != null ? user.getContact() : "");
            userJson.addProperty("memberSince", memberSince);
            userJson.addProperty("tier", "TIER 1 CITIZEN");
            root.add("user", userJson);

            JsonObject statsJson = new JsonObject();
            statsJson.addProperty("ordersCount", orders.size());
            statsJson.addProperty("totalSpent", totalSpent.toPlainString());
            root.add("stats", statsJson);

            JsonArray addressArray = new JsonArray();
            for (UserAddress a : addresses) {
                JsonObject aJson = new JsonObject();
                aJson.addProperty("id", a.getId());
                aJson.addProperty("address", a.getAddress());
                aJson.addProperty("isDefault", a.isDefault());
                addressArray.add(aJson);
            }
            root.add("addresses", addressArray);

            DateTimeFormatter orderDtf = DateTimeFormatter.ofPattern("MMM dd, yyyy");
            JsonArray orderArray = new JsonArray();
            for (Order o : orders) {
                JsonObject oJson = new JsonObject();
                oJson.addProperty("id", o.getId());
                oJson.addProperty("orderNo", o.getOrderNo());
                oJson.addProperty("totalAmount", o.getTotalAmount() != null ? o.getTotalAmount().toPlainString() : "0.00");
                oJson.addProperty("status", o.getOrderStatus() != null ? o.getOrderStatus().getStatus() : "PROCESSING");
                oJson.addProperty("date", o.getAddedAt() != null ? o.getAddedAt().format(orderDtf) : "");
                orderArray.add(oJson);
            }
            root.add("orders", orderArray);

            resp.getWriter().write(gson.toJson(root));
        } catch (Exception e) {
            System.err.println("Profile fetch error: " + e.getMessage());
            e.printStackTrace();
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to load profile data: " + e.getMessage())));
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        HttpSession httpSession = req.getSession(false);
        if (httpSession == null || httpSession.getAttribute("user") == null) {
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Unauthorized: Please sign in")));
            return;
        }

        User sessionUser = (User) httpSession.getAttribute("user");

        JsonObject payload;
        try {
            payload = gson.fromJson(req.getReader(), JsonObject.class);
        } catch (Exception e) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid JSON payload")));
            return;
        }

        if (payload == null) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Request payload is empty")));
            return;
        }

        String action = payload.has("action") ? payload.get("action").getAsString() : "updateProfile";

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            User user = session.get(User.class, sessionUser.getId());
            if (user == null) {
                resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "User not found")));
                return;
            }

            if ("updateProfile".equalsIgnoreCase(action)) {
                if (payload.has("firstName")) {
                    String firstName = payload.get("firstName").getAsString().trim();
                    if (!firstName.isEmpty()) {
                        user.setFirstName(firstName);
                    }
                }

                if (payload.has("lastName")) {
                    String lastName = payload.get("lastName").getAsString().trim();
                    if (!lastName.isEmpty()) {
                        user.setLastName(lastName);
                    }
                }

                if (payload.has("contact")) {
                    String contact = payload.get("contact").getAsString().trim().replaceAll("[^0-9]", "");
                    if (contact.length() > 10) {
                        contact = contact.substring(contact.length() - 10);
                    }
                    user.setContact(contact);
                }

                if (payload.has("newPassword")) {
                    String newPass = payload.get("newPassword").getAsString().trim();
                    if (!newPass.isEmpty()) {
                        String currentPass = payload.has("currentPassword") ? payload.get("currentPassword").getAsString() : "";
                        if (!user.getPassword().equals(currentPass)) {
                            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Current password does not match")));
                            return;
                        }
                        if (newPass.length() < 6) {
                            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "New password must be at least 6 characters")));
                            return;
                        }
                        user.setPassword(newPass);
                    }
                }

                user.setUpdatedAt(LocalDateTime.now());

                Transaction tx = session.beginTransaction();
                session.merge(user);
                tx.commit();

                httpSession.setAttribute("user", user);

                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Profile updated successfully")));
                return;
            }

            if ("addAddress".equalsIgnoreCase(action)) {
                if (!payload.has("address") || payload.get("address").getAsString().trim().isEmpty()) {
                    resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Delivery address is required")));
                    return;
                }

                String addressText = payload.get("address").getAsString().trim();
                if (addressText.length() > 100) {
                    addressText = addressText.substring(0, 100);
                }

                Long count = session.createQuery("SELECT COUNT(a.id) FROM UserAddress a WHERE a.user.id = :userId", Long.class)
                        .setParameter("userId", user.getId())
                        .uniqueResult();

                boolean isDefault = (count == null || count == 0);

                UserAddress newAddress = new UserAddress();
                newAddress.setUser(user);
                newAddress.setAddress(addressText);
                newAddress.setDefault(isDefault);

                Transaction tx = session.beginTransaction();
                session.persist(newAddress);
                tx.commit();

                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Address saved successfully")));
                return;
            }

            if ("deleteAddress".equalsIgnoreCase(action)) {
                if (!payload.has("addressId")) {
                    resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Address ID is required")));
                    return;
                }

                int addressId = payload.get("addressId").getAsInt();
                UserAddress address = session.get(UserAddress.class, addressId);

                if (address == null || address.getUser().getId() != user.getId()) {
                    resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Address not found or unauthorized")));
                    return;
                }

                Transaction tx = session.beginTransaction();
                session.remove(address);
                tx.commit();

                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Address removed successfully")));
                return;
            }

            if ("setDefaultAddress".equalsIgnoreCase(action)) {
                if (!payload.has("addressId")) {
                    resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Address ID is required")));
                    return;
                }

                int addressId = payload.get("addressId").getAsInt();
                List<UserAddress> addresses = session.createQuery(
                        "FROM UserAddress WHERE user.id = :userId", UserAddress.class)
                        .setParameter("userId", user.getId())
                        .list();

                Transaction tx = session.beginTransaction();
                for (UserAddress a : addresses) {
                    a.setDefault(a.getId() == addressId);
                    session.merge(a);
                }
                tx.commit();

                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Default address set successfully")));
                return;
            }

            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Unknown action: " + action)));

        } catch (Exception e) {
            System.err.println("Profile update error: " + e.getMessage());
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Operation failed: " + e.getMessage())));
        }
    }
}
