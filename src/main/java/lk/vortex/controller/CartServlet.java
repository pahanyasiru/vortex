package lk.vortex.controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.entity.*;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

@WebServlet(name = "CartServlet", urlPatterns = {"/api/cart", "/api/user/cart"})
public class CartServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        HttpSession httpSession = req.getSession(false);
        User sessionUser = httpSession != null ? (User) httpSession.getAttribute("user") : null;

        if (sessionUser == null) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Guest cart", Collections.emptyList())));
            return;
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Cart> cartItems = session.createQuery(
                    "FROM Cart c JOIN FETCH c.stock s JOIN FETCH s.product p JOIN FETCH s.color cl JOIN FETCH s.size sz WHERE c.user.id = :uid AND c.deletedAt IS NULL",
                    Cart.class
            ).setParameter("uid", sessionUser.getId()).list();

            List<Map<String, Object>> result = new ArrayList<>();
            for (Cart c : cartItems) {
                Map<String, Object> map = new HashMap<>();
                map.put("cartId", c.getId());
                map.put("id", "vtx-" + String.format("%03d", c.getStock().getProduct().getId()));
                map.put("productId", c.getStock().getProduct().getId());
                map.put("sku", "VTX-" + String.format("%03d", c.getStock().getProduct().getId()) + "-" + c.getStock().getSize().getSize());
                map.put("title", c.getStock().getProduct().getName());
                map.put("price", c.getStock().getProduct().getPrice());
                map.put("quantity", c.getQty());
                map.put("size", c.getStock().getSize().getSize());
                map.put("color", c.getStock().getColor().getColor());
                map.put("maxStock", c.getStock().getStocksRemaining());

                List<String> images = session.createQuery(
                        "SELECT pi.imageUrl FROM ProductImage pi WHERE pi.product.id = :pid", String.class
                ).setParameter("pid", c.getStock().getProduct().getId()).list();

                map.put("image", !images.isEmpty() ? images.get(0) : "assets/tee.jpg");
                result.add(map);
            }

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Cart retrieved", result)));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to load cart: " + e.getMessage())));
        }
    }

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

        HttpSession httpSession = req.getSession(false);
        User sessionUser = httpSession != null ? (User) httpSession.getAttribute("user") : null;

        String action = body.get("action") != null ? String.valueOf(body.get("action")) : "add";

        if (sessionUser == null) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Client storage cart acknowledged")));
            return;
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Transaction tx = session.beginTransaction();

            if ("clear".equalsIgnoreCase(action)) {
                session.createMutationQuery("UPDATE Cart c SET c.deletedAt = :now WHERE c.user.id = :uid AND c.deletedAt IS NULL")
                        .setParameter("now", LocalDateTime.now())
                        .setParameter("uid", sessionUser.getId())
                        .executeUpdate();
                tx.commit();
                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Cart cleared")));
                return;
            }

            if ("remove".equalsIgnoreCase(action)) {
                if (body.get("cartId") != null) {
                    int cartId = (int) Math.round(Double.parseDouble(String.valueOf(body.get("cartId"))));
                    session.createMutationQuery("UPDATE Cart c SET c.deletedAt = :now WHERE c.id = :cid AND c.user.id = :uid")
                            .setParameter("now", LocalDateTime.now())
                            .setParameter("cid", cartId)
                            .setParameter("uid", sessionUser.getId())
                            .executeUpdate();
                } else if (body.get("productId") != null) {
                    int prodId = Integer.parseInt(String.valueOf(body.get("productId")).replaceAll("[^0-9]", ""));
                    if (body.get("color") != null && body.get("size") != null) {
                        session.createMutationQuery("UPDATE Cart c SET c.deletedAt = :now WHERE c.stock.product.id = :pid AND LOWER(c.stock.color.color) = :col AND UPPER(c.stock.size.size) = :sz AND c.user.id = :uid AND c.deletedAt IS NULL")
                                .setParameter("now", LocalDateTime.now())
                                .setParameter("pid", prodId)
                                .setParameter("col", String.valueOf(body.get("color")).toLowerCase().trim())
                                .setParameter("sz", String.valueOf(body.get("size")).toUpperCase().trim())
                                .setParameter("uid", sessionUser.getId())
                                .executeUpdate();
                    } else {
                        session.createMutationQuery("UPDATE Cart c SET c.deletedAt = :now WHERE c.stock.product.id = :pid AND c.user.id = :uid AND c.deletedAt IS NULL")
                                .setParameter("now", LocalDateTime.now())
                                .setParameter("pid", prodId)
                                .setParameter("uid", sessionUser.getId())
                                .executeUpdate();
                    }
                }
                tx.commit();
                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Item removed from cart")));
                return;
            }

            int qty = 1;
            if (body.get("quantity") != null) {
                try {
                    qty = (int) Math.round(Double.parseDouble(String.valueOf(body.get("quantity"))));
                } catch (Exception ignored) {
                }
            }

            String sizeStr = body.get("size") != null ? String.valueOf(body.get("size")).trim() : "M";
            String colorStr = body.get("color") != null ? String.valueOf(body.get("color")).trim() : "Standard";

            Product product = null;
            if (body.get("productId") != null) {
                String idRaw = String.valueOf(body.get("productId")).replaceAll("[^0-9]", "");
                if (!idRaw.isEmpty()) {
                    product = session.get(Product.class, Integer.parseInt(idRaw));
                }
            }

            if (product == null) {
                product = session.createQuery("FROM Product ORDER BY id ASC", Product.class).setMaxResults(1).uniqueResult();
            }

            if (product == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Product catalog is empty")));
                return;
            }

            if ("update".equalsIgnoreCase(action)) {
                Cart c = null;
                if (body.get("cartId") != null) {
                    int cId = (int) Math.round(Double.parseDouble(String.valueOf(body.get("cartId"))));
                    c = session.get(Cart.class, cId);
                } else {
                    c = session.createQuery(
                            "FROM Cart c WHERE c.user.id = :uid AND c.stock.product.id = :pid AND LOWER(c.stock.color.color) = :col AND UPPER(c.stock.size.size) = :sz AND c.deletedAt IS NULL",
                            Cart.class
                    ).setParameter("uid", sessionUser.getId())
                     .setParameter("pid", product.getId())
                     .setParameter("col", colorStr.toLowerCase())
                     .setParameter("sz", sizeStr.toUpperCase())
                     .setMaxResults(1)
                     .uniqueResult();
                }

                if (c != null && c.getUser().getId() == sessionUser.getId() && c.getDeletedAt() == null) {
                    if (qty <= 0) {
                        c.setDeletedAt(LocalDateTime.now());
                        session.merge(c);
                        tx.commit();
                        resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Item removed from cart")));
                        return;
                    }
                    if (qty > c.getStock().getStocksRemaining()) {
                        resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Requested quantity exceeds available stock (" + c.getStock().getStocksRemaining() + " units available)")));
                        return;
                    }
                    c.setQty(qty);
                    session.merge(c);
                    tx.commit();
                    resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Cart quantity updated")));
                    return;
                }
            }

            Stock stock = session.createQuery(
                    "FROM Stock s WHERE s.product.id = :pid AND LOWER(s.color.color) = :col AND UPPER(s.size.size) = :sz",
                    Stock.class
            ).setParameter("pid", product.getId())
             .setParameter("col", colorStr.toLowerCase())
             .setParameter("sz", sizeStr.toUpperCase())
             .setMaxResults(1)
             .uniqueResult();

            if (stock == null) {
                stock = session.createQuery(
                        "FROM Stock s WHERE s.product.id = :pid", Stock.class
                ).setParameter("pid", product.getId()).setMaxResults(1).uniqueResult();
            }

            if (stock == null) {
                Color col = session.createQuery("FROM Color WHERE LOWER(color) = :c", Color.class)
                        .setParameter("c", colorStr.toLowerCase()).setMaxResults(1).uniqueResult();
                if (col == null) col = session.get(Color.class, 1);

                Size sz = session.createQuery("FROM Size WHERE UPPER(size) = :s", Size.class)
                        .setParameter("s", sizeStr.toUpperCase()).setMaxResults(1).uniqueResult();
                if (sz == null) sz = session.get(Size.class, 3);

                stock = new Stock();
                stock.setProduct(product);
                stock.setColor(col);
                stock.setSize(sz);
                stock.setStocksRemaining(20);
                session.persist(stock);
                session.flush();
            }

            if (stock.getStocksRemaining() <= 0) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Selected variant is currently out of stock")));
                return;
            }

            Cart existingCart = session.createQuery(
                    "FROM Cart c WHERE c.user.id = :uid AND c.stock.id = :sid AND c.deletedAt IS NULL",
                    Cart.class
            ).setParameter("uid", sessionUser.getId())
             .setParameter("sid", stock.getId())
             .setMaxResults(1)
             .uniqueResult();

            int targetQty = (existingCart != null) ? (existingCart.getQty() + qty) : qty;
            if (targetQty > stock.getStocksRemaining()) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Requested quantity exceeds available stock (" + stock.getStocksRemaining() + " units available)")));
                return;
            }

            if (existingCart != null) {
                existingCart.setQty(targetQty);
                session.merge(existingCart);
            } else {
                Cart newCart = new Cart();
                newCart.setUser(sessionUser);
                newCart.setStock(stock);
                newCart.setQty(qty);
                newCart.setAddedAt(LocalDateTime.now());
                session.persist(newCart);
            }

            tx.commit();
            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Synchronized to user bag")));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Cart update failed: " + e.getMessage())));
        }
    }
}
