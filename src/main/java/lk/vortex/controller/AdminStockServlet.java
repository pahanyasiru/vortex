package lk.vortex.controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.entity.Color;
import lk.vortex.entity.Product;
import lk.vortex.entity.Size;
import lk.vortex.entity.Stock;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet(name = "AdminStockServlet", urlPatterns = {"/api/admin/stocks", "/api/stocks", "/api/stock"})
public class AdminStockServlet extends HttpServlet {

    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        String productIdParam = req.getParameter("productId");
        if (productIdParam == null) productIdParam = req.getParameter("id");

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            if (productIdParam != null && !productIdParam.trim().isEmpty()) {
                int prodId;
                try {
                    prodId = Integer.parseInt(productIdParam.trim().replaceAll("[^0-9]", ""));
                } catch (Exception e) {
                    prodId = 1;
                }

                String colorIdParam = req.getParameter("colorId");
                String colorParam = req.getParameter("color");
                if (colorParam == null) colorParam = req.getParameter("colorName");

                String sizeIdParam = req.getParameter("sizeId");
                String sizeParam = req.getParameter("size");
                if (sizeParam == null) sizeParam = req.getParameter("sizeName");

                StringBuilder hql = new StringBuilder("FROM Stock s JOIN FETCH s.product p JOIN FETCH s.color c JOIN FETCH s.size sz WHERE s.product.id = :pid");
                Map<String, Object> queryParams = new HashMap<>();
                queryParams.put("pid", prodId);

                if (colorIdParam != null && !colorIdParam.trim().isEmpty()) {
                    try {
                        queryParams.put("cid", Integer.parseInt(colorIdParam.trim()));
                        hql.append(" AND s.color.id = :cid");
                    } catch (Exception ignored) {
                    }
                } else if (colorParam != null && !colorParam.trim().isEmpty() && !"all".equalsIgnoreCase(colorParam.trim())) {
                    queryParams.put("cname", "%" + colorParam.trim().toLowerCase() + "%");
                    hql.append(" AND LOWER(s.color.color) LIKE :cname");
                }

                if (sizeIdParam != null && !sizeIdParam.trim().isEmpty()) {
                    try {
                        queryParams.put("sid", Integer.parseInt(sizeIdParam.trim()));
                        hql.append(" AND s.size.id = :sid");
                    } catch (Exception ignored) {
                    }
                } else if (sizeParam != null && !sizeParam.trim().isEmpty() && !"all".equalsIgnoreCase(sizeParam.trim())) {
                    queryParams.put("sname", sizeParam.trim().toUpperCase());
                    hql.append(" AND UPPER(s.size.size) = :sname");
                }

                hql.append(" ORDER BY s.stocksRemaining DESC");

                var query = session.createQuery(hql.toString(), Stock.class);
                for (Map.Entry<String, Object> entry : queryParams.entrySet()) {
                    query.setParameter(entry.getKey(), entry.getValue());
                }

                Stock matchedStock = query.setMaxResults(1).uniqueResult();

                if (matchedStock != null) {
                    Map<String, Object> stockData = new HashMap<>();
                    stockData.put("id", matchedStock.getId());
                    stockData.put("stockId", matchedStock.getId());
                    stockData.put("productId", matchedStock.getProduct().getId());
                    stockData.put("productName", matchedStock.getProduct().getName());
                    stockData.put("colorId", matchedStock.getColor().getId());
                    stockData.put("color", matchedStock.getColor().getColor());
                    stockData.put("sizeId", matchedStock.getSize().getId());
                    stockData.put("size", matchedStock.getSize().getSize());
                    stockData.put("stocks_remaining", matchedStock.getStocksRemaining());
                    stockData.put("stocksRemaining", matchedStock.getStocksRemaining());
                    stockData.put("inStock", matchedStock.getStocksRemaining() > 0);

                    resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Stock variant located", stockData)));
                } else {
                    Map<String, Object> emptyData = new HashMap<>();
                    emptyData.put("id", 0);
                    emptyData.put("stockId", 0);
                    emptyData.put("productId", prodId);
                    emptyData.put("stocks_remaining", 0);
                    emptyData.put("stocksRemaining", 0);
                    emptyData.put("inStock", false);

                    resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Variant currently out of stock", emptyData)));
                }
                return;
            }

            List<Stock> stocks = session.createQuery(
                    "FROM Stock s JOIN FETCH s.product p JOIN FETCH s.color c JOIN FETCH s.size sz ORDER BY s.id ASC",
                    Stock.class
            ).list();

            List<Map<String, Object>> list = new ArrayList<>();
            for (Stock s : stocks) {
                Map<String, Object> map = new HashMap<>();
                map.put("id", s.getId());
                map.put("productId", "vtx-" + String.format("%03d", s.getProduct().getId()));
                map.put("rawProductId", s.getProduct().getId());
                map.put("productName", s.getProduct().getName());
                map.put("color", s.getColor() != null ? s.getColor().getColor() : "Standard");
                map.put("colorId", s.getColor() != null ? s.getColor().getId() : 1);
                map.put("size", s.getSize() != null ? s.getSize().getSize() : "M");
                map.put("sizeId", s.getSize() != null ? s.getSize().getId() : 3);
                map.put("stocks_remaining", s.getStocksRemaining());
                map.put("stocksRemaining", s.getStocksRemaining());
                map.put("threshold", 5);
                list.add(map);
            }

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Stocks retrieved", list)));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to load stocks: " + e.getMessage())));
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

            int stockId = 0;
            int newQty = -1;
            int delta = 0;
            String action = null;
            Object prodIdObj = null;
            Object colorIdObj = null;
            Object sizeIdObj = null;

            if (body != null) {
                if (body.containsKey("action")) action = String.valueOf(body.get("action"));
                if (body.containsKey("stockId")) {
                    stockId = (int) Math.round(Double.parseDouble(String.valueOf(body.get("stockId"))));
                } else if (body.containsKey("id")) {
                    stockId = (int) Math.round(Double.parseDouble(String.valueOf(body.get("id"))));
                }
                if (body.containsKey("stocks_remaining")) {
                    newQty = (int) Math.round(Double.parseDouble(String.valueOf(body.get("stocks_remaining"))));
                } else if (body.containsKey("newQty")) {
                    newQty = (int) Math.round(Double.parseDouble(String.valueOf(body.get("newQty"))));
                } else if (body.containsKey("quantity")) {
                    newQty = (int) Math.round(Double.parseDouble(String.valueOf(body.get("quantity"))));
                }
                if (body.containsKey("delta")) {
                    delta = (int) Math.round(Double.parseDouble(String.valueOf(body.get("delta"))));
                }
                prodIdObj = body.get("productId");
                colorIdObj = body.get("colorId");
                if (colorIdObj == null) colorIdObj = body.get("color");
                sizeIdObj = body.get("sizeId");
                if (sizeIdObj == null) sizeIdObj = body.get("size");
            } else {
                action = req.getParameter("action");
                String idParam = req.getParameter("stockId");
                if (idParam == null) idParam = req.getParameter("id");
                if (idParam != null) {
                    stockId = (int) Math.round(Double.parseDouble(idParam));
                }
                String qtyParam = req.getParameter("newQty");
                if (qtyParam == null) qtyParam = req.getParameter("stocks_remaining");
                if (qtyParam == null) qtyParam = req.getParameter("quantity");
                if (qtyParam != null) {
                    newQty = (int) Math.round(Double.parseDouble(qtyParam));
                }
                String deltaParam = req.getParameter("delta");
                if (deltaParam != null) {
                    delta = (int) Math.round(Double.parseDouble(deltaParam));
                }
                prodIdObj = req.getParameter("productId");
                colorIdObj = req.getParameter("colorId");
                if (colorIdObj == null) colorIdObj = req.getParameter("color");
                sizeIdObj = req.getParameter("sizeId");
                if (sizeIdObj == null) sizeIdObj = req.getParameter("size");
            }

            Transaction tx = session.beginTransaction();

            if ("create".equalsIgnoreCase(action) || ("create_stock".equalsIgnoreCase(action)) || (stockId <= 0 && prodIdObj != null && colorIdObj != null && sizeIdObj != null)) {
                int prodId;
                try {
                    prodId = (int) Math.round(Double.parseDouble(String.valueOf(prodIdObj).trim()));
                } catch (Exception e) {
                    prodId = 1;
                }
                Product product = session.get(Product.class, prodId);
                if (product == null) {
                    resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Product not found")));
                    return;
                }

                Color color = null;
                try {
                    int cId = (int) Math.round(Double.parseDouble(String.valueOf(colorIdObj).trim()));
                    color = session.get(Color.class, cId);
                } catch (Exception ignored) {
                }
                if (color == null) {
                    String colStr = String.valueOf(colorIdObj).trim().toLowerCase();
                    color = session.createQuery("FROM Color WHERE LOWER(color) LIKE :c", Color.class)
                            .setParameter("c", "%" + colStr + "%").setMaxResults(1).uniqueResult();
                }
                if (color == null) color = session.get(Color.class, 1);

                Size size = null;
                try {
                    int sId = (int) Math.round(Double.parseDouble(String.valueOf(sizeIdObj).trim()));
                    size = session.get(Size.class, sId);
                } catch (Exception ignored) {
                }
                if (size == null) {
                    String szStr = String.valueOf(sizeIdObj).trim().toUpperCase();
                    size = session.createQuery("FROM Size WHERE UPPER(size) = :s", Size.class)
                            .setParameter("s", szStr).setMaxResults(1).uniqueResult();
                }
                if (size == null) size = session.get(Size.class, 3);

                Stock existing = session.createQuery(
                        "FROM Stock s WHERE s.product.id = :pid AND s.color.id = :cid AND s.size.id = :sid",
                        Stock.class
                ).setParameter("pid", product.getId())
                 .setParameter("cid", color.getId())
                 .setParameter("sid", size.getId())
                 .setMaxResults(1)
                 .uniqueResult();

                int qty = newQty >= 0 ? newQty : 10;
                if (existing != null) {
                    existing.setStocksRemaining(existing.getStocksRemaining() + qty);
                    session.merge(existing);
                    tx.commit();
                    resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Stock variant updated", existing.getStocksRemaining())));
                } else {
                    Stock newStock = new Stock();
                    newStock.setProduct(product);
                    newStock.setColor(color);
                    newStock.setSize(size);
                    newStock.setStocksRemaining(qty);
                    session.persist(newStock);
                    tx.commit();
                    resp.getWriter().write(gson.toJson(new ResponseDTO(true, "New stock permutation created", newStock.getId())));
                }
                return;
            }

            if (stockId > 0) {
                Stock stock = session.get(Stock.class, stockId);
                if (stock == null) {
                    resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Stock item not found")));
                    return;
                }

                if (newQty >= 0) {
                    stock.setStocksRemaining(Math.max(0, newQty));
                } else if (delta != 0) {
                    stock.setStocksRemaining(Math.max(0, stock.getStocksRemaining() + delta));
                }

                session.merge(stock);
                tx.commit();

                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Stock calibrated successfully", stock.getStocksRemaining())));
            } else {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Missing stock identification parameters")));
            }
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Stock update failed: " + e.getMessage())));
        }
    }
}
