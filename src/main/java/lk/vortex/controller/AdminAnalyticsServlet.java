package lk.vortex.controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.entity.Order;
import lk.vortex.entity.OrderItem;
import lk.vortex.entity.OrderStatus;
import lk.vortex.entity.Stock;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet(name = "AdminAnalyticsServlet", urlPatterns = {"/api/admin/analytics"})
public class AdminAnalyticsServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            BigDecimal totalRevenue = session.createQuery(
                    "SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o", BigDecimal.class
            ).uniqueResult();

            Long totalOrders = session.createQuery(
                    "SELECT COUNT(o.id) FROM Order o", Long.class
            ).uniqueResult();

            Long activeStock = session.createQuery(
                    "SELECT COALESCE(SUM(s.stocksRemaining), 0) FROM Stock s", Long.class
            ).uniqueResult();

            Long criticalCount = session.createQuery(
                    "SELECT COUNT(s.id) FROM Stock s WHERE s.stocksRemaining <= 5", Long.class
            ).uniqueResult();

            List<Order> orderEntities = session.createQuery(
                    "FROM Order o JOIN FETCH o.orderStatus os JOIN FETCH o.user u ORDER BY o.id DESC", Order.class
            ).list();

            List<Map<String, Object>> ordersList = new ArrayList<>();
            for (Order o : orderEntities) {
                Map<String, Object> om = new HashMap<>();
                om.put("id", o.getId());
                om.put("orderId", o.getOrderNo() != null ? o.getOrderNo() : ("VTX-2026-" + o.getId()));

                Map<String, Object> customer = new HashMap<>();
                customer.put("name", (o.getUser().getFirstName() + " " + o.getUser().getLastName()).trim());
                customer.put("email", o.getUser().getEmail());
                om.put("customer", customer);

                List<OrderItem> items = session.createQuery(
                        "FROM OrderItem oi JOIN FETCH oi.stock st JOIN FETCH st.product pr WHERE oi.order.id = :oid",
                        OrderItem.class
                ).setParameter("oid", o.getId()).list();

                List<Map<String, Object>> itemsList = new ArrayList<>();
                for (OrderItem oi : items) {
                    Map<String, Object> im = new HashMap<>();
                    im.put("title", oi.getStock().getProduct().getName());
                    im.put("quantity", oi.getQty());
                    im.put("price", oi.getPrice());
                    itemsList.add(im);
                }
                om.put("items", itemsList);
                om.put("total", o.getTotalAmount());
                om.put("status", o.getOrderStatus().getStatus());
                om.put("date", o.getAddedAt().toLocalDate().toString());

                ordersList.add(om);
            }

            List<Stock> lowStocks = session.createQuery(
                    "FROM Stock s JOIN FETCH s.product p JOIN FETCH s.color c JOIN FETCH s.size sz WHERE s.stocksRemaining <= 5 ORDER BY s.stocksRemaining ASC",
                    Stock.class
            ).list();

            List<Map<String, Object>> lowStockList = new ArrayList<>();
            for (Stock s : lowStocks) {
                Map<String, Object> sm = new HashMap<>();
                sm.put("id", s.getId());
                sm.put("productName", s.getProduct().getName());
                sm.put("color", s.getColor().getColor());
                sm.put("size", s.getSize().getSize());
                sm.put("stocks_remaining", s.getStocksRemaining());
                sm.put("threshold", 5);
                lowStockList.add(sm);
            }

            Map<String, Object> data = new HashMap<>();
            data.put("totalRevenue", totalRevenue != null ? totalRevenue : BigDecimal.ZERO);
            data.put("totalOrders", totalOrders != null ? totalOrders : 0);
            data.put("activeStockUnits", activeStock != null ? activeStock : 0);
            data.put("criticalLowStockCount", criticalCount != null ? criticalCount : 0);
            data.put("orders", ordersList);
            data.put("lowStockItems", lowStockList);

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Analytics retrieved", data)));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to load analytics: " + e.getMessage())));
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Map<String, Object> body = null;
            try {
                body = gson.fromJson(req.getReader(), Map.class);
            } catch (Exception ignored) {
            }

            String orderIdStr = null;
            String newStatusStr = null;

            if (body != null) {
                orderIdStr = String.valueOf(body.get("orderId"));
                newStatusStr = String.valueOf(body.get("newStatus"));
            } else {
                orderIdStr = req.getParameter("orderId");
                newStatusStr = req.getParameter("newStatus");
            }

            if (orderIdStr == null || newStatusStr == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "orderId and newStatus are required")));
                return;
            }

            Order order = null;
            try {
                int id = Integer.parseInt(orderIdStr.replaceAll("[^0-9]", ""));
                order = session.get(Order.class, id);
            } catch (Exception ignored) {
            }

            if (order == null) {
                order = session.createQuery("FROM Order WHERE orderNo = :ono", Order.class)
                        .setParameter("ono", orderIdStr)
                        .uniqueResult();
            }

            if (order == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Order not found")));
                return;
            }

            OrderStatus status = session.createQuery("FROM OrderStatus WHERE UPPER(status) = :st", OrderStatus.class)
                    .setParameter("st", newStatusStr.trim().toUpperCase())
                    .uniqueResult();

            if (status == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid order status")));
                return;
            }

            Transaction tx = session.beginTransaction();
            order.setOrderStatus(status);
            session.merge(order);
            tx.commit();

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Order status updated successfully", status.getStatus())));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Status update failed: " + e.getMessage())));
        }
    }
}
