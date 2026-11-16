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
import lk.vortex.util.MailUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@WebServlet(name = "OrderServlet", urlPatterns = {"/api/orders", "/api/user/orders"})
public class OrderServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        HttpSession httpSession = req.getSession(false);
        User sessionUser = httpSession != null ? (User) httpSession.getAttribute("user") : null;
        String emailParam = req.getParameter("email");
        String idParam = req.getParameter("orderId");

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Order> orders;

            if (idParam != null && !idParam.trim().isEmpty()) {
                String cleanId = idParam.trim();
                orders = session.createQuery(
                        "FROM Order o JOIN FETCH o.orderStatus JOIN FETCH o.user JOIN FETCH o.userAddress WHERE o.orderNo = :ono",
                        Order.class
                ).setParameter("ono", cleanId).list();
            } else if (sessionUser != null) {
                boolean isAdmin = sessionUser.getUserRole() != null && sessionUser.getUserRole().getId() <= 2;
                String scopeParam = req.getParameter("all");
                if (isAdmin && "true".equalsIgnoreCase(scopeParam)) {
                    orders = session.createQuery(
                            "FROM Order o JOIN FETCH o.orderStatus JOIN FETCH o.user JOIN FETCH o.userAddress ORDER BY o.id DESC",
                            Order.class
                    ).list();
                } else {
                    orders = session.createQuery(
                            "FROM Order o JOIN FETCH o.orderStatus JOIN FETCH o.user JOIN FETCH o.userAddress WHERE o.user.id = :uid ORDER BY o.id DESC",
                            Order.class
                    ).setParameter("uid", sessionUser.getId()).list();
                }
            } else if (emailParam != null && !emailParam.trim().isEmpty()) {
                orders = session.createQuery(
                        "FROM Order o JOIN FETCH o.orderStatus JOIN FETCH o.user JOIN FETCH o.userAddress WHERE LOWER(o.user.email) = :em ORDER BY o.id DESC",
                        Order.class
                ).setParameter("em", emailParam.trim().toLowerCase()).list();
            } else {
                orders = session.createQuery(
                        "FROM Order o JOIN FETCH o.orderStatus JOIN FETCH o.user JOIN FETCH o.userAddress ORDER BY o.id DESC",
                        Order.class
                ).setMaxResults(10).list();
            }

            DateTimeFormatter dtf = DateTimeFormatter.ofPattern("MMM dd, yyyy");
            List<Map<String, Object>> resultList = new ArrayList<>();

            for (Order o : orders) {
                Map<String, Object> orderMap = new HashMap<>();
                orderMap.put("id", o.getId());
                orderMap.put("orderId", o.getOrderNo() != null ? o.getOrderNo() : ("VTX-2026-" + o.getId()));
                orderMap.put("date", o.getAddedAt() != null ? o.getAddedAt().format(dtf).toUpperCase() : "RECENT");
                orderMap.put("status", o.getOrderStatus() != null ? o.getOrderStatus().getStatus() : "PROCESSING");
                orderMap.put("trackingCode", "VTX-EXP-" + o.getId() + "-LK");
                orderMap.put("paymentMethod", "CREDIT CARD (VISA/MASTERCARD)");
                orderMap.put("subtotal", o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO);
                orderMap.put("shippingCost", BigDecimal.ZERO);
                orderMap.put("total", o.getTotalAmount() != null ? o.getTotalAmount() : BigDecimal.ZERO);

                Map<String, Object> customerMap = new HashMap<>();
                String custName = (o.getUser().getFirstName() + " " + o.getUser().getLastName()).trim();
                customerMap.put("name", custName);
                customerMap.put("email", o.getUser().getEmail());
                customerMap.put("phone", o.getUser().getContact() != null ? o.getUser().getContact() : "+94 77 000 0000");
                customerMap.put("address", o.getUserAddress() != null ? o.getUserAddress().getAddress() : "Colombo, Sri Lanka");
                orderMap.put("customer", customerMap);

                List<OrderItem> items = session.createQuery(
                        "FROM OrderItem oi JOIN FETCH oi.stock st JOIN FETCH st.product pr JOIN FETCH st.color c JOIN FETCH st.size sz WHERE oi.order.id = :oid",
                        OrderItem.class
                ).setParameter("oid", o.getId()).list();

                List<Map<String, Object>> itemsList = new ArrayList<>();
                for (OrderItem oi : items) {
                    Map<String, Object> itemMap = new HashMap<>();
                    itemMap.put("id", "vtx-" + String.format("%03d", oi.getStock().getProduct().getId()));
                    itemMap.put("rawId", oi.getStock().getProduct().getId());
                    itemMap.put("title", oi.getStock().getProduct().getName());
                    itemMap.put("color", oi.getStock().getColor() != null ? oi.getStock().getColor().getColor() : "Standard");
                    itemMap.put("size", oi.getStock().getSize() != null ? oi.getStock().getSize().getSize() : "M");
                    itemMap.put("sku", oi.getItemNo() != null ? oi.getItemNo() : ("VTX-SKU-" + oi.getId()));
                    itemMap.put("price", oi.getPrice());
                    itemMap.put("quantity", oi.getQty());

                    List<String> images = session.createQuery(
                            "SELECT pi.imageUrl FROM ProductImage pi WHERE pi.product.id = :pid", String.class
                    ).setParameter("pid", oi.getStock().getProduct().getId()).list();

                    itemMap.put("image", !images.isEmpty() ? images.get(0) : "assets/tee.jpg");
                    itemsList.add(itemMap);
                }

                orderMap.put("items", itemsList);
                resultList.add(orderMap);
            }

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Orders retrieved", resultList)));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to load orders: " + e.getMessage())));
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

        Map<String, Object> customerData = null;
        if (body.get("customer") instanceof Map) {
            customerData = (Map<String, Object>) body.get("customer");
        }

        String email = null;
        String name = "Guest Client";
        String phone = "0770000000";
        String addressLine = "Colombo, Sri Lanka";

        if (customerData != null) {
            if (customerData.get("email") != null) email = String.valueOf(customerData.get("email")).trim();
            if (customerData.get("name") != null) name = String.valueOf(customerData.get("name")).trim();
            if (customerData.get("phone") != null) phone = String.valueOf(customerData.get("phone")).trim();
            if (customerData.get("address") != null) addressLine = String.valueOf(customerData.get("address")).trim();
        }

        if ((email == null || email.isEmpty()) && sessionUser != null) {
            email = sessionUser.getEmail();
        }

        if (email == null || email.isEmpty()) {
            email = "client." + System.currentTimeMillis() + "@vortex-technical.lk";
        }

        BigDecimal total = BigDecimal.ZERO;
        if (body.get("total") != null) {
            try {
                total = new BigDecimal(String.valueOf(body.get("total")).replaceAll("[^0-9.]", ""));
            } catch (Exception ignored) {
            }
        }

        String orderNo = body.get("orderId") != null ? String.valueOf(body.get("orderId")).trim() : null;
        if (orderNo == null || orderNo.isEmpty()) {
            orderNo = "VTX-" + (int) (10000 + Math.random() * 90000);
        }
        if (orderNo.length() > 15) {
            orderNo = orderNo.substring(0, 15);
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Transaction tx = session.beginTransaction();

            User user = null;
            if (sessionUser != null) {
                user = session.get(User.class, sessionUser.getId());
            }

            if (user == null) {
                user = session.createQuery("FROM User WHERE LOWER(email) = :em", User.class)
                        .setParameter("em", email.toLowerCase())
                        .uniqueResult();
            }

            if (user == null) {
                user = new User();
                String[] nameParts = name.split(" ", 2);
                user.setFirstName(nameParts[0].trim());
                user.setLastName(nameParts.length > 1 ? nameParts[1].trim() : "Client");
                user.setEmail(email.toLowerCase());
                String cleanContact = phone.replaceAll("[^0-9]", "");
                if (cleanContact.length() > 10) cleanContact = cleanContact.substring(cleanContact.length() - 10);
                user.setContact(cleanContact);
                user.setPassword("Guest@" + (int)(1000 + Math.random() * 9000));
                user.setVerified(true);
                user.setCreatedAt(LocalDateTime.now());
                UserRole role = session.get(UserRole.class, 3);
                if (role == null) {
                    role = session.createQuery("FROM UserRole WHERE id = 3", UserRole.class).uniqueResult();
                }
                user.setUserRole(role);
                session.persist(user);
                session.flush();
            }

            UserAddress userAddress = session.createQuery(
                    "FROM UserAddress WHERE user.id = :uid ORDER BY isDefault DESC", UserAddress.class
            ).setParameter("uid", user.getId()).setMaxResults(1).uniqueResult();

            if (userAddress == null) {
                userAddress = new UserAddress();
                userAddress.setUser(user);
                if (addressLine.length() > 100) addressLine = addressLine.substring(0, 100);
                userAddress.setAddress(addressLine);
                userAddress.setDefault(true);
                session.persist(userAddress);
                session.flush();
            }

            OrderStatus orderStatus = session.createQuery(
                    "FROM OrderStatus WHERE UPPER(status) = 'PROCESSING'", OrderStatus.class
            ).uniqueResult();

            if (orderStatus == null) {
                orderStatus = session.get(OrderStatus.class, 1);
            }
            if (orderStatus == null) {
                orderStatus = new OrderStatus();
                orderStatus.setStatus("PROCESSING");
                session.persist(orderStatus);
                session.flush();
            }

            Order order = new Order();
            order.setOrderNo(orderNo);
            order.setUser(user);
            order.setUserAddress(userAddress);
            order.setOrderStatus(orderStatus);
            order.setTotalAmount(total);
            order.setAddedAt(LocalDateTime.now());
            session.persist(order);
            session.flush();

            List<Map<String, Object>> items = null;
            if (body.get("items") instanceof List) {
                items = (List<Map<String, Object>>) body.get("items");
            }

            if (items != null) {
                int itemIdx = 1;
                for (Map<String, Object> itemMap : items) {
                    String title = itemMap.get("title") != null ? String.valueOf(itemMap.get("title")).trim() : "";
                    String colorStr = itemMap.get("color") != null ? String.valueOf(itemMap.get("color")).trim() : "Standard";
                    String sizeStr = itemMap.get("size") != null ? String.valueOf(itemMap.get("size")).trim() : "M";

                    int qty = 1;
                    if (itemMap.get("quantity") != null) {
                        try {
                            qty = (int) Math.round(Double.parseDouble(String.valueOf(itemMap.get("quantity"))));
                        } catch (Exception ignored) {
                        }
                    }

                    BigDecimal itemPrice = BigDecimal.ZERO;
                    if (itemMap.get("price") != null) {
                        try {
                            itemPrice = new BigDecimal(String.valueOf(itemMap.get("price")).replaceAll("[^0-9.]", ""));
                        } catch (Exception ignored) {
                        }
                    }

                    Product product = null;
                    if (itemMap.get("id") != null) {
                        String idRaw = String.valueOf(itemMap.get("id")).replaceAll("[^0-9]", "");
                        if (!idRaw.isEmpty()) {
                            product = session.get(Product.class, Integer.parseInt(idRaw));
                        }
                    }

                    if (product == null && !title.isEmpty()) {
                        product = session.createQuery("FROM Product WHERE LOWER(name) = :nm", Product.class)
                                .setParameter("nm", title.toLowerCase())
                                .setMaxResults(1)
                                .uniqueResult();
                    }

                    if (product == null) {
                        product = session.createQuery("FROM Product ORDER BY id ASC", Product.class)
                                .setMaxResults(1)
                                .uniqueResult();
                    }

                    Stock stock = null;
                    if (product != null) {
                        stock = session.createQuery(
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
                    }

                    if (stock == null && product != null) {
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
                        stock.setStocksRemaining(25);
                        session.persist(stock);
                        session.flush();
                    }

                    if (stock != null) {
                        OrderItem orderItem = new OrderItem();
                        String itemNo = "ITM-" + order.getId() + "-" + itemIdx;
                        if (itemNo.length() > 15) itemNo = itemNo.substring(0, 15);
                        orderItem.setItemNo(itemNo);
                        orderItem.setOrder(order);
                        orderItem.setStock(stock);
                        orderItem.setQty(qty);
                        orderItem.setPrice(itemPrice);
                        orderItem.setAddedAt(LocalDateTime.now());
                        session.persist(orderItem);

                        int remaining = stock.getStocksRemaining() - qty;
                        stock.setStocksRemaining(Math.max(0, remaining));
                        session.merge(stock);
                    }

                    itemIdx++;
                }
            }

            session.createMutationQuery("UPDATE Cart c SET c.deletedAt = :now WHERE c.user.id = :uid AND c.deletedAt IS NULL")
                    .setParameter("now", LocalDateTime.now())
                    .setParameter("uid", user.getId())
                    .executeUpdate();

            tx.commit();

            String clientName = (user.getFirstName() + " " + user.getLastName()).trim();
            String trackingCode = "VTX-EXP-" + order.getId() + "-LK";
            String orderDate = order.getAddedAt() != null ? order.getAddedAt().format(DateTimeFormatter.ofPattern("MMM dd, yyyy")).toUpperCase() : "RECENT";
            String destination = userAddress != null ? userAddress.getAddress() : addressLine;
            String payMethod = body.get("paymentMethod") != null ? String.valueOf(body.get("paymentMethod")).toUpperCase() : "CREDIT CARD (AUTHORIZED)";

            MailUtil.sendOrderInvoiceEmail(
                    user.getEmail(),
                    clientName,
                    order.getOrderNo(),
                    trackingCode,
                    orderDate,
                    destination,
                    items,
                    order.getTotalAmount(),
                    payMethod
            );

            Map<String, Object> respData = new HashMap<>();
            respData.put("orderId", order.getOrderNo());
            respData.put("id", order.getId());
            respData.put("status", "PROCESSING");
            respData.put("trackingCode", trackingCode);
            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Order confirmed and stored in database", respData)));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Order placement failed: " + e.getMessage())));
        }
    }
}
