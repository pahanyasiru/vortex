package lk.vortex.controller;

import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.entity.*;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.query.Query;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;

@WebServlet(name = "ProductServlet", urlPatterns = {"/api/products"})
public class ProductServlet extends HttpServlet {

    protected final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        String idParam = req.getParameter("id");

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            if (idParam != null && !idParam.trim().isEmpty()) {
                int prodId;
                try {
                    prodId = Integer.parseInt(idParam.trim().replaceAll("[^0-9]", ""));
                } catch (Exception e) {
                    prodId = 1;
                }
                Product p = session.get(Product.class, prodId);
                if (p == null) {
                    p = session.createQuery("FROM Product ORDER BY id ASC", Product.class).setMaxResults(1).uniqueResult();
                }

                if (p != null) {
                    Map<String, Object> map = buildProductMap(session, p);
                    resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Product retrieved", map)));
                } else {
                    resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Product not found")));
                }
                return;
            }

            String search = req.getParameter("search");
            if (search == null || search.trim().isEmpty()) {
                search = req.getParameter("q");
            }
            if (search == null || search.trim().isEmpty()) {
                search = req.getParameter("keyword");
            }

            String category = req.getParameter("category");
            if (category == null || category.trim().isEmpty()) {
                category = req.getParameter("categoryId");
            }

            String gender = req.getParameter("gender");
            if (gender == null || gender.trim().isEmpty()) {
                gender = req.getParameter("genderId");
            }

            String minPriceStr = req.getParameter("minPrice");
            String maxPriceStr = req.getParameter("maxPrice");
            String sizeParam = req.getParameter("size");
            String colorParam = req.getParameter("color");
            String inStockParam = req.getParameter("inStock");
            String sortParam = req.getParameter("sort");
            if (sortParam == null || sortParam.trim().isEmpty()) {
                sortParam = req.getParameter("sortBy");
            }

            int page = 1;
            int limit = 9;
            boolean isPaginated = false;

            String pageParam = req.getParameter("page");
            if (pageParam != null && !pageParam.trim().isEmpty()) {
                try {
                    page = Math.max(1, Integer.parseInt(pageParam.trim()));
                    isPaginated = true;
                } catch (Exception ignored) {
                }
            }

            String limitParam = req.getParameter("limit");
            if (limitParam == null || limitParam.trim().isEmpty()) {
                limitParam = req.getParameter("pageSize");
            }
            if (limitParam == null || limitParam.trim().isEmpty()) {
                limitParam = req.getParameter("perPage");
            }
            if (limitParam != null && !limitParam.trim().isEmpty()) {
                try {
                    limit = Math.max(1, Integer.parseInt(limitParam.trim()));
                    isPaginated = true;
                } catch (Exception ignored) {
                }
            }

            StringBuilder hql = new StringBuilder("SELECT DISTINCT p FROM Product p LEFT JOIN p.category cat LEFT JOIN p.gender gen LEFT JOIN p.keywords kw WHERE p.deletedAt IS NULL");
            StringBuilder countHql = new StringBuilder("SELECT COUNT(DISTINCT p) FROM Product p LEFT JOIN p.category cat LEFT JOIN p.gender gen LEFT JOIN p.keywords kw WHERE p.deletedAt IS NULL");
            Map<String, Object> params = new HashMap<>();

            if (search != null && !search.trim().isEmpty()) {
                String kw = "%" + search.trim().toLowerCase() + "%";
                String clause = " AND (LOWER(p.name) LIKE :searchKw OR LOWER(p.description) LIKE :searchKw OR LOWER(kw.keyword) LIKE :searchKw)";
                hql.append(clause);
                countHql.append(clause);
                params.put("searchKw", kw);
            }

            if (category != null && !category.trim().isEmpty() && !"all".equalsIgnoreCase(category.trim())) {
                String catVal = category.trim().toLowerCase();
                if ("tees".equals(catVal) || "t-shirts".equals(catVal) || "t shirts".equals(catVal) || "signature tops".equals(catVal)) {
                    String clause = " AND (LOWER(cat.category) LIKE '%tee%' OR LOWER(cat.category) LIKE '%shirt%' OR cat.id = 1)";
                    hql.append(clause);
                    countHql.append(clause);
                } else if ("hoodies".equals(catVal) || "outerwear".equals(catVal) || "capsule outerwear".equals(catVal)) {
                    String clause = " AND (LOWER(cat.category) LIKE '%hoodie%' OR LOWER(cat.category) LIKE '%outerwear%' OR cat.id = 3)";
                    hql.append(clause);
                    countHql.append(clause);
                } else if ("sportswear".equals(catVal) || "athletic matrix".equals(catVal)) {
                    String clause = " AND (LOWER(cat.category) LIKE '%sport%' OR cat.id = 2)";
                    hql.append(clause);
                    countHql.append(clause);
                } else if ("pants".equals(catVal) || "bottoms".equals(catVal) || "technical bottoms".equals(catVal)) {
                    String clause = " AND (LOWER(cat.category) LIKE '%pant%' OR cat.id = 4)";
                    hql.append(clause);
                    countHql.append(clause);
                } else {
                    try {
                        int catId = Integer.parseInt(catVal);
                        String clause = " AND cat.id = :catId";
                        hql.append(clause);
                        countHql.append(clause);
                        params.put("catId", catId);
                    } catch (NumberFormatException nfe) {
                        String clause = " AND (LOWER(cat.category) = :catName OR LOWER(cat.category) LIKE :catLike)";
                        hql.append(clause);
                        countHql.append(clause);
                        params.put("catName", catVal);
                        params.put("catLike", "%" + catVal + "%");
                    }
                }
            }

            if (gender != null && !gender.trim().isEmpty() && !"all".equalsIgnoreCase(gender.trim())) {
                String genVal = gender.trim().toLowerCase();
                if ("unisex".equals(genVal)) {
                    String clause = " AND LOWER(gen.gender) = 'unisex'";
                    hql.append(clause);
                    countHql.append(clause);
                } else if ("men".equals(genVal) || "mens".equals(genVal)) {
                    String clause = " AND (LOWER(gen.gender) = 'men' OR LOWER(gen.gender) = 'unisex')";
                    hql.append(clause);
                    countHql.append(clause);
                } else if ("women".equals(genVal) || "womens".equals(genVal)) {
                    String clause = " AND (LOWER(gen.gender) = 'women' OR LOWER(gen.gender) = 'unisex')";
                    hql.append(clause);
                    countHql.append(clause);
                } else {
                    try {
                        int genId = Integer.parseInt(genVal);
                        String clause = " AND gen.id = :genId";
                        hql.append(clause);
                        countHql.append(clause);
                        params.put("genId", genId);
                    } catch (NumberFormatException nfe) {
                        String clause = " AND LOWER(gen.gender) = :genName";
                        hql.append(clause);
                        countHql.append(clause);
                        params.put("genName", genVal);
                    }
                }
            }

            if (minPriceStr != null && !minPriceStr.trim().isEmpty()) {
                try {
                    BigDecimal minP = new BigDecimal(minPriceStr.trim().replaceAll("[^0-9.]", ""));
                    if (minP.compareTo(BigDecimal.ZERO) >= 0) {
                        String clause = " AND p.price >= :minPrice";
                        hql.append(clause);
                        countHql.append(clause);
                        params.put("minPrice", minP);
                    }
                } catch (Exception ignored) {
                }
            }

            if (maxPriceStr != null && !maxPriceStr.trim().isEmpty()) {
                try {
                    BigDecimal maxP = new BigDecimal(maxPriceStr.trim().replaceAll("[^0-9.]", ""));
                    if (maxP.compareTo(BigDecimal.ZERO) > 0) {
                        String clause = " AND p.price <= :maxPrice";
                        hql.append(clause);
                        countHql.append(clause);
                        params.put("maxPrice", maxP);
                    }
                } catch (Exception ignored) {
                }
            }

            if (sizeParam != null && !sizeParam.trim().isEmpty() && !"all".equalsIgnoreCase(sizeParam.trim())) {
                String sz = sizeParam.trim().toUpperCase();
                String clause = " AND (EXISTS (SELECT 1 FROM p.sizes s WHERE UPPER(s.size) = :szVal) OR EXISTS (SELECT 1 FROM Stock st WHERE st.product.id = p.id AND UPPER(st.size.size) = :szVal AND st.stocksRemaining > 0))";
                hql.append(clause);
                countHql.append(clause);
                params.put("szVal", sz);
            }

            if (colorParam != null && !colorParam.trim().isEmpty() && !"all".equalsIgnoreCase(colorParam.trim())) {
                String col = "%" + colorParam.trim().toLowerCase() + "%";
                String clause = " AND (EXISTS (SELECT 1 FROM p.colors c WHERE LOWER(c.color) LIKE :colVal) OR EXISTS (SELECT 1 FROM Stock st WHERE st.product.id = p.id AND LOWER(st.color.color) LIKE :colVal AND st.stocksRemaining > 0))";
                hql.append(clause);
                countHql.append(clause);
                params.put("colVal", col);
            }

            if ("true".equalsIgnoreCase(inStockParam) || "1".equals(inStockParam)) {
                String clause = " AND EXISTS (SELECT 1 FROM Stock st WHERE st.product.id = p.id AND st.stocksRemaining > 0)";
                hql.append(clause);
                countHql.append(clause);
            }

            Query<Long> countQuery = session.createQuery(countHql.toString(), Long.class);
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                countQuery.setParameter(entry.getKey(), entry.getValue());
            }
            Long totalCountLong = countQuery.uniqueResult();
            int totalCount = totalCountLong != null ? totalCountLong.intValue() : 0;
            int totalPages = limit > 0 ? (int) Math.ceil((double) totalCount / limit) : 1;
            if (totalPages < 1) totalPages = 1;

            if (sortParam != null) {
                String sp = sortParam.trim().toLowerCase();
                if ("price-low".equals(sp) || "price_asc".equals(sp) || "asc".equals(sp) || "low".equals(sp)) {
                    hql.append(" ORDER BY p.price ASC");
                } else if ("price-high".equals(sp) || "price_desc".equals(sp) || "desc".equals(sp) || "high".equals(sp)) {
                    hql.append(" ORDER BY p.price DESC");
                } else if ("newest".equals(sp) || "date_desc".equals(sp) || "new".equals(sp) || "added_at".equals(sp)) {
                    hql.append(" ORDER BY p.addedAt DESC");
                } else {
                    hql.append(" ORDER BY p.id DESC");
                }
            } else {
                hql.append(" ORDER BY p.id DESC");
            }

            Query<Product> query = session.createQuery(hql.toString(), Product.class);
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                query.setParameter(entry.getKey(), entry.getValue());
            }

            if (isPaginated) {
                query.setFirstResult((page - 1) * limit);
                query.setMaxResults(limit);
            }

            List<Product> products = query.list();
            List<Map<String, Object>> result = new ArrayList<>();
            for (Product p : products) {
                result.add(buildProductMap(session, p));
            }

            if (isPaginated) {
                Map<String, Object> pageData = new HashMap<>();
                pageData.put("products", result);
                pageData.put("items", result);
                pageData.put("totalCount", totalCount);
                pageData.put("total", totalCount);
                pageData.put("totalPages", totalPages);
                pageData.put("page", page);
                pageData.put("currentPage", page);
                pageData.put("limit", limit);
                pageData.put("pageSize", limit);
                pageData.put("hasNext", page < totalPages);
                pageData.put("hasPrev", page > 1);
                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Products retrieved", pageData)));
            } else {
                resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Products retrieved", result)));
            }
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to load products: " + e.getMessage())));
        }
    }

    public Map<String, Object> buildProductMap(Session session, Product p) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", p.getId());
        map.put("sku", "VTX-" + String.format("%03d", p.getId()));
        map.put("title", p.getName());
        map.put("name", p.getName());
        map.put("description", p.getDescription());
        map.put("price", p.getPrice());
        map.put("categoryId", p.getCategory() != null ? p.getCategory().getId() : 1);
        String catSlug = p.getCategory() != null ? p.getCategory().getCategory() : "tees";
        map.put("category", catSlug);
        map.put("categoryName", getCategoryDisplayName(catSlug));
        map.put("genderId", p.getGender() != null ? p.getGender().getId() : 3);
        map.put("gender", p.getGender() != null ? p.getGender().getGender() : "unisex");
        map.put("isKokoAvailable", p.isKokoAvailable());
        map.put("isMintAvailable", p.isMintAvailable());
        map.put("isReturnable", p.isReturnable() != null ? p.isReturnable() : true);
        map.put("isDeleted", p.getDeletedAt() != null);
        map.put("status", p.getDeletedAt() != null ? "SOFT_DELETED" : "ACTIVE");
        map.put("createdAt", p.getAddedAt() != null ? p.getAddedAt().toLocalDate().toString() : "");
        map.put("rating", 4.9);
        map.put("reviewsCount", 28 + (p.getId() * 3));
        map.put("gsm", 280 + (p.getId() * 20 % 200));
        map.put("badge", "VORTEX PREMIUM [0" + p.getId() + "/250]");
        map.put("fabric", "100% Engineered Long-Staple Cotton Matrix");
        map.put("fit", "Architectural Boxy Cut / Ergonomic Retention");

        List<String> images = session.createQuery(
                "SELECT pi.imageUrl FROM ProductImage pi WHERE pi.product.id = :pid", String.class
        ).setParameter("pid", p.getId()).list();

        String defaultImage = "assets/tee.jpg";
        if (p.getId() == 2) defaultImage = "assets/sportswear.jpg";
        else if (p.getId() == 3) defaultImage = "assets/hoodie.jpg";
        else if (p.getId() == 4) defaultImage = "assets/pants.jpg";
        else if (p.getId() == 5) defaultImage = "assets/tee_detail.jpg";
        else if (p.getId() == 6) defaultImage = "assets/hoodie_back.jpg";
        else if (p.getId() == 7) defaultImage = "assets/hoodie.jpg";

        String primaryImg = !images.isEmpty() ? images.get(0) : defaultImage;
        map.put("images", images.isEmpty() ? List.of(primaryImg) : images);
        map.put("gallery", images.isEmpty() ? List.of(primaryImg) : images);
        map.put("image", primaryImg);

        Long totalStock = session.createQuery(
                "SELECT COALESCE(SUM(s.stocksRemaining), 0) FROM Stock s WHERE s.product.id = :pid", Long.class
        ).setParameter("pid", p.getId()).uniqueResult();

        map.put("stock", totalStock != null && totalStock > 0 ? totalStock.intValue() : 25);

        List<String> sizeNames = new ArrayList<>();
        for (Size s : p.getSizes()) {
            sizeNames.add(s.getSize());
        }
        if (sizeNames.isEmpty()) {
            List<String> stockSizes = session.createQuery(
                    "SELECT DISTINCT s.size.size FROM Stock s WHERE s.product.id = :pid", String.class
            ).setParameter("pid", p.getId()).list();
            if (!stockSizes.isEmpty()) {
                sizeNames.addAll(stockSizes);
            } else {
                sizeNames = List.of("S", "M", "L", "XL");
            }
        }
        map.put("sizes", sizeNames);

        List<Map<String, String>> colorList = new ArrayList<>();
        for (Color c : p.getColors()) {
            Map<String, String> cMap = new HashMap<>();
            cMap.put("name", c.getColor());
            cMap.put("hex", getColorHex(c.getColor()));
            colorList.add(cMap);
        }
        if (colorList.isEmpty()) {
            List<Color> stockColors = session.createQuery(
                    "SELECT DISTINCT s.color FROM Stock s WHERE s.product.id = :pid", Color.class
            ).setParameter("pid", p.getId()).list();
            for (Color c : stockColors) {
                Map<String, String> cMap = new HashMap<>();
                cMap.put("name", c.getColor());
                cMap.put("hex", getColorHex(c.getColor()));
                colorList.add(cMap);
            }
            if (colorList.isEmpty()) {
                Map<String, String> defaultColor = new HashMap<>();
                defaultColor.put("name", "Onyx Black");
                defaultColor.put("hex", "#0a0a0c");
                colorList.add(defaultColor);
            }
        }
        map.put("colors", colorList);

        return map;
    }

    public String getCategoryDisplayName(String slug) {
        if (slug == null) return "Apparel";
        String lower = slug.toLowerCase();
        if ("tees".equals(lower) || "t shirts".equals(lower)) return "Signature Tops";
        if ("sportswear".equals(lower)) return "Athletic Matrix";
        if ("outerwear".equals(lower) || "hoodies".equals(lower)) return "Capsule Outerwear";
        if ("pants".equals(lower)) return "Bottoms";
        return slug.substring(0, 1).toUpperCase() + slug.substring(1);
    }

    public String getColorHex(String colorName) {
        if (colorName == null) return "#0a0a0c";
        String lower = colorName.toLowerCase();
        if (lower.contains("black") || lower.contains("onyx")) return "#0a0a0c";
        if (lower.contains("white")) return "#f0f0f2";
        if (lower.contains("gray") || lower.contains("ash")) return "#7a7a82";
        if (lower.contains("navy") || lower.contains("blue")) return "#162238";
        if (lower.contains("olive") || lower.contains("green")) return "#404537";
        if (lower.contains("slate") || lower.contains("desert")) return "#878680";
        return "#3a3a40";
    }

    public Category resolveCategory(Session session, String val) {
        if (val == null) val = "tees";
        val = val.trim().toLowerCase();
        try {
            int id = Integer.parseInt(val);
            Category c = session.get(Category.class, id);
            if (c != null) return c;
        } catch (NumberFormatException ignored) {
        }
        Category c = session.createQuery("FROM Category WHERE LOWER(category) = :cat", Category.class)
                .setParameter("cat", val)
                .uniqueResult();
        if (c != null) return c;
        return session.get(Category.class, 1);
    }

    public Gender resolveGender(Session session, String val) {
        if (val == null) val = "unisex";
        val = val.trim().toLowerCase();
        try {
            int id = Integer.parseInt(val);
            Gender g = session.get(Gender.class, id);
            if (g != null) return g;
        } catch (NumberFormatException ignored) {
        }
        Gender g = session.createQuery("FROM Gender WHERE LOWER(gender) = :gen", Gender.class)
                .setParameter("gen", val)
                .uniqueResult();
        if (g != null) return g;
        return session.get(Gender.class, 3);
    }
}
