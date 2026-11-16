package lk.vortex.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import lk.vortex.dto.ResponseDTO;
import lk.vortex.entity.*;
import lk.vortex.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;

@WebServlet(name = "AdminProductServlet", urlPatterns = {"/api/admin/products"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024 * 2,
        maxFileSize = 1024 * 1024 * 10,
        maxRequestSize = 1024 * 1024 * 50
)
public class AdminProductServlet extends ProductServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        String idParam = req.getParameter("id");
        if (idParam != null && !idParam.trim().isEmpty()) {
            super.doGet(req, resp);
            return;
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Product> products = session.createQuery("FROM Product p ORDER BY p.id DESC", Product.class).list();
            List<Map<String, Object>> result = new ArrayList<>();
            for (Product p : products) {
                result.add(buildProductMap(session, p));
            }
            resp.getWriter().write(gson.toJson(new ResponseDTO(true, "Products retrieved", result)));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to load products: " + e.getMessage())));
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        handleSoftDelete(req, resp, true);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        String contentType = req.getContentType();
        boolean isMultipart = contentType != null && contentType.toLowerCase().contains("multipart/form-data");

        String action = req.getParameter("action");
        if (action == null && !isMultipart) {
            try {
                Map<String, Object> body = gson.fromJson(req.getReader(), Map.class);
                if (body != null && body.containsKey("action")) {
                    action = String.valueOf(body.get("action"));
                }
            } catch (Exception ignored) {
            }
        }

        if ("soft_delete".equalsIgnoreCase(action) || "delete".equalsIgnoreCase(action)) {
            handleSoftDelete(req, resp, true);
            return;
        }

        if ("restore".equalsIgnoreCase(action)) {
            handleSoftDelete(req, resp, false);
            return;
        }

        if (isMultipart) {
            handleSaveMultipartProduct(req, resp);
        } else {
            handleSaveJsonProduct(req, resp);
        }
    }

    private void handleSoftDelete(HttpServletRequest req, HttpServletResponse resp, boolean softDelete) throws IOException {
        String idStr = req.getParameter("id");
        if (idStr == null || idStr.trim().isEmpty()) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Product ID is required")));
            return;
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Transaction tx = session.beginTransaction();
            int id = Integer.parseInt(idStr.replaceAll("[^0-9]", ""));
            Product product = session.get(Product.class, id);
            if (product == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Product not found")));
                return;
            }

            product.setDeletedAt(softDelete ? LocalDateTime.now() : null);
            session.merge(product);
            tx.commit();

            String msg = softDelete ? "Product marked as SOFT_DELETED" : "Product restored to ACTIVE catalog";
            resp.getWriter().write(gson.toJson(new ResponseDTO(true, msg)));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Operation failed: " + e.getMessage())));
        }
    }

    private void handleSaveMultipartProduct(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        String idParam = req.getParameter("id");
        String name = req.getParameter("title");
        if (name == null || name.trim().isEmpty()) {
            name = req.getParameter("name");
        }
        String description = req.getParameter("description");
        String priceStr = req.getParameter("price");
        String categoryParam = req.getParameter("category");
        String genderParam = req.getParameter("gender");
        String kokoParam = req.getParameter("isKokoAvailable");
        String mintParam = req.getParameter("isMintAvailable");
        String returnableParam = req.getParameter("isReturnable");

        if (name == null || name.trim().isEmpty() || priceStr == null || priceStr.trim().isEmpty()) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Product title and price are required")));
            return;
        }

        BigDecimal price;
        try {
            price = new BigDecimal(priceStr.replaceAll("[^0-9.]", ""));
        } catch (Exception e) {
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Invalid price value")));
            return;
        }

        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Transaction tx = session.beginTransaction();

            Product product;
            boolean isNew = idParam == null || idParam.trim().isEmpty() || "0".equals(idParam);
            if (!isNew) {
                int id = Integer.parseInt(idParam.replaceAll("[^0-9]", ""));
                product = session.get(Product.class, id);
                if (product == null) {
                    product = new Product();
                    product.setAddedAt(LocalDateTime.now());
                    isNew = true;
                }
            } else {
                product = new Product();
                product.setAddedAt(LocalDateTime.now());
            }

            product.setName(name.trim());
            product.setDescription(description != null ? description.trim() : "");
            product.setPrice(price);
            product.setKokoAvailable("true".equalsIgnoreCase(kokoParam) || "1".equals(kokoParam));
            product.setMintAvailable("true".equalsIgnoreCase(mintParam) || "1".equals(mintParam));
            product.setReturnable(!"false".equalsIgnoreCase(returnableParam) && !"0".equals(returnableParam));

            Category category = resolveCategory(session, categoryParam);
            product.setCategory(category);

            Gender gender = resolveGender(session, genderParam);
            product.setGender(gender);

            if (isNew) {
                session.persist(product);
            } else {
                session.merge(product);
            }

            session.flush();

            String srcAssetsPath = System.getProperty("user.dir") + File.separator + "src" + File.separator + "main" + File.separator + "webapp" + File.separator + "assets";
            File srcAssetsDir = new File(srcAssetsPath);
            if (!srcAssetsDir.exists()) {
                srcAssetsDir.mkdirs();
            }

            String realAssetsPath = req.getServletContext().getRealPath("/assets");
            File realAssetsDir = realAssetsPath != null ? new File(realAssetsPath) : null;
            if (realAssetsDir != null && !realAssetsDir.exists()) {
                realAssetsDir.mkdirs();
            }

            for (Part part : req.getParts()) {
                if ("images".equals(part.getName()) && part.getSize() > 0) {
                    String submittedFileName = Paths.get(part.getSubmittedFileName()).getFileName().toString();
                    if (!submittedFileName.trim().isEmpty()) {
                        String ext = submittedFileName.contains(".") ? submittedFileName.substring(submittedFileName.lastIndexOf(".")) : ".jpg";
                        String newFileName = "prod_" + product.getId() + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;
                        File srcTargetFile = new File(srcAssetsDir, newFileName);

                        try (InputStream in = part.getInputStream()) {
                            Files.copy(in, srcTargetFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        }

                        if (realAssetsDir != null) {
                            File realTargetFile = new File(realAssetsDir, newFileName);
                            Files.copy(srcTargetFile.toPath(), realTargetFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        }

                        ProductImage pi = new ProductImage();
                        pi.setProduct(product);
                        pi.setImageUrl("assets/" + newFileName);
                        session.persist(pi);
                    }
                }
            }

            tx.commit();

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, isNew ? "Product created successfully" : "Product updated successfully")));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to save product: " + e.getMessage())));
        }
    }

    private void handleSaveJsonProduct(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Map<String, Object> data = gson.fromJson(req.getReader(), Map.class);
            if (data == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Empty request body")));
                return;
            }

            String name = (String) data.get("title");
            if (name == null || name.trim().isEmpty()) {
                name = (String) data.get("name");
            }
            Object priceObj = data.get("price");
            if (name == null || priceObj == null) {
                resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Title and price are required")));
                return;
            }

            BigDecimal price = new BigDecimal(String.valueOf(priceObj));
            String description = (String) data.getOrDefault("description", "");
            String categoryVal = String.valueOf(data.getOrDefault("category", "tees"));
            String genderVal = String.valueOf(data.getOrDefault("gender", "unisex"));

            Transaction tx = session.beginTransaction();

            Object idObj = data.get("id");
            Product product;
            boolean isNew = idObj == null;
            if (!isNew) {
                int id = (int) Math.round(Double.parseDouble(String.valueOf(idObj)));
                product = session.get(Product.class, id);
                if (product == null) {
                    product = new Product();
                    product.setAddedAt(LocalDateTime.now());
                    isNew = true;
                }
            } else {
                product = new Product();
                product.setAddedAt(LocalDateTime.now());
            }

            product.setName(name.trim());
            product.setDescription(description);
            product.setPrice(price);
            product.setKokoAvailable(Boolean.parseBoolean(String.valueOf(data.getOrDefault("isKokoAvailable", true))));
            product.setMintAvailable(Boolean.parseBoolean(String.valueOf(data.getOrDefault("isMintAvailable", true))));
            product.setReturnable(Boolean.parseBoolean(String.valueOf(data.getOrDefault("isReturnable", true))));

            product.setCategory(resolveCategory(session, categoryVal));
            product.setGender(resolveGender(session, genderVal));

            if (isNew) {
                session.persist(product);
            } else {
                session.merge(product);
            }

            session.flush();

            if (data.containsKey("imageUrl")) {
                String imgUrl = String.valueOf(data.get("imageUrl"));
                if (imgUrl != null && !imgUrl.trim().isEmpty()) {
                    ProductImage pi = new ProductImage();
                    pi.setProduct(product);
                    pi.setImageUrl(imgUrl.trim());
                    session.persist(pi);
                }
            }

            tx.commit();

            resp.getWriter().write(gson.toJson(new ResponseDTO(true, isNew ? "Product created successfully" : "Product updated successfully")));
        } catch (Exception e) {
            e.printStackTrace();
            resp.getWriter().write(gson.toJson(new ResponseDTO(false, "Failed to save product: " + e.getMessage())));
        }
    }
}
