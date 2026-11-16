package lk.vortex.util;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class MailUtil {

    private static final String APP_EMAIL = "pahan.windows10@gmail.com";
    private static final String APP_PASSWORD = "ghjhnmspkwbcsssi";

    private static Session createMailSession() {
        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.ssl.trust", "smtp.gmail.com");

        return Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(APP_EMAIL, APP_PASSWORD);
            }
        });
    }

    public static void sendVerificationEmail(String recipientEmail, String code) {
        System.out.println("VORTEX Verification Code for [" + recipientEmail + "]: " + code);
        new Thread(() -> {
            try {
                Session session = createMailSession();
                Message message = new MimeMessage(session);
                message.setFrom(new InternetAddress(APP_EMAIL, "VORTEX Security"));
                message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipientEmail));
                message.setSubject("VORTEX Account Verification Key");

                String html = "<div style=\"font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; max-width: 580px; margin: 0 auto; background: #ffffff; border: 1px solid #eaeaea; border-radius: 8px; overflow: hidden;\">"
                        + "<div style=\"background: #0a0a0c; padding: 24px 32px; color: #ffffff;\">"
                        + "<h1 style=\"margin: 0; font-size: 18px; letter-spacing: 2px; font-weight: 700;\">VORTEX // SECURITY</h1>"
                        + "</div>"
                        + "<div style=\"padding: 32px;\">"
                        + "<p style=\"font-size: 14px; color: #555555; margin-bottom: 24px;\">Use the single-use 6-digit key below to activate your VORTEX account profile.</p>"
                        + "<div style=\"background: #f4f4f5; padding: 20px; border-radius: 6px; text-align: center; margin-bottom: 24px;\">"
                        + "<span style=\"font-family: monospace; font-size: 32px; font-weight: 800; letter-spacing: 8px; color: #0a0a0c;\">" + code + "</span>"
                        + "</div>"
                        + "<p style=\"font-size: 12px; color: #888888; line-height: 1.6;\">This activation code will expire in 15 minutes. Never disclose this code to anyone.</p>"
                        + "</div>"
                        + "<div style=\"background: #fafafa; padding: 16px 32px; border-top: 1px solid #eaeaea; font-size: 11px; color: #999999; text-align: center;\">"
                        + "&copy; 2026 VORTEX APPAREL. ALL RIGHTS RESERVED."
                        + "</div>"
                        + "</div>";

                message.setContent(html, "text/html; charset=utf-8");
                Transport.send(message);
            } catch (Exception e) {
                System.err.println("SMTP dispatch exception: " + e.getMessage());
            }
        }).start();
    }

    public static void sendPasswordResetEmail(String recipientEmail, String customerName, String resetCode) {
        System.out.println("VORTEX Password Reset Key for [" + recipientEmail + "]: " + resetCode);
        new Thread(() -> {
            try {
                Session session = createMailSession();
                Message message = new MimeMessage(session);
                message.setFrom(new InternetAddress(APP_EMAIL, "VORTEX Security"));
                message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipientEmail));
                message.setSubject("VORTEX Security: Password Reset Key");

                String greeting = customerName != null && !customerName.isEmpty() ? customerName : "Client";
                String html = "<div style=\"font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; max-width: 580px; margin: 0 auto; background: #ffffff; border: 1px solid #eaeaea; border-radius: 8px; overflow: hidden;\">"
                        + "<div style=\"background: #0a0a0c; padding: 24px 32px; color: #ffffff;\">"
                        + "<h1 style=\"margin: 0; font-size: 18px; letter-spacing: 2px; font-weight: 700;\">VORTEX // ACCESS RECOVERY</h1>"
                        + "</div>"
                        + "<div style=\"padding: 32px;\">"
                        + "<p style=\"font-size: 14px; color: #333333; margin-top: 0;\">Hello " + greeting + ",</p>"
                        + "<p style=\"font-size: 14px; color: #555555; line-height: 1.5;\">A password reset request was initiated for your VORTEX client account. Enter the verification code below on the password reset terminal to configure your new password.</p>"
                        + "<div style=\"background: #f4f4f5; padding: 20px; border-radius: 6px; text-align: center; margin: 24px 0;\">"
                        + "<span style=\"font-family: monospace; font-size: 32px; font-weight: 800; letter-spacing: 8px; color: #0a0a0c;\">" + resetCode + "</span>"
                        + "</div>"
                        + "<p style=\"font-size: 12px; color: #888888; line-height: 1.6;\">This single-use security key expires in 15 minutes. If you did not make this request, you can safely ignore this email; your current password remains protected.</p>"
                        + "</div>"
                        + "<div style=\"background: #fafafa; padding: 16px 32px; border-top: 1px solid #eaeaea; font-size: 11px; color: #999999; text-align: center;\">"
                        + "&copy; 2026 VORTEX APPAREL. ALL RIGHTS RESERVED."
                        + "</div>"
                        + "</div>";

                message.setContent(html, "text/html; charset=utf-8");
                Transport.send(message);
            } catch (Exception e) {
                System.err.println("SMTP reset dispatch exception: " + e.getMessage());
            }
        }).start();
    }

    public static void sendOrderInvoiceEmail(
            String recipientEmail,
            String customerName,
            String orderNo,
            String trackingCode,
            String orderDate,
            String deliveryAddress,
            List<Map<String, Object>> items,
            BigDecimal totalAmount,
            String paymentMethod
    ) {
        System.out.println("Dispatching VORTEX Order Invoice for [" + recipientEmail + "], Order: " + orderNo);
        new Thread(() -> {
            try {
                Session session = createMailSession();
                Message message = new MimeMessage(session);
                message.setFrom(new InternetAddress(APP_EMAIL, "VORTEX Orders"));
                message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipientEmail));
                message.setSubject("Order Confirmed & Official Invoice: " + orderNo);

                StringBuilder itemsHtml = new StringBuilder();
                if (items != null) {
                    for (Map<String, Object> item : items) {
                        String title = String.valueOf(item.getOrDefault("title", "Product"));
                        String color = String.valueOf(item.getOrDefault("color", "Standard"));
                        String size = String.valueOf(item.getOrDefault("size", "M"));
                        int qty = 1;
                        if (item.get("quantity") != null) {
                            try {
                                qty = (int) Math.round(Double.parseDouble(String.valueOf(item.get("quantity"))));
                            } catch (Exception ignored) {
                            }
                        }

                        BigDecimal price = BigDecimal.ZERO;
                        if (item.get("price") != null) {
                            try {
                                price = new BigDecimal(String.valueOf(item.get("price")).replaceAll("[^0-9.]", ""));
                            } catch (Exception ignored) {
                            }
                        }

                        BigDecimal lineTotal = price.multiply(BigDecimal.valueOf(qty));

                        itemsHtml.append("<tr style=\"border-bottom: 1px solid #eaeaea;\">")
                                .append("<td style=\"padding: 12px 8px; font-size: 13px; font-weight: 600; color: #111;\">")
                                .append(title)
                                .append("<div style=\"font-size: 11px; font-weight: 400; color: #666; margin-top: 2px;\">Color: ")
                                .append(color).append(" &bull; Size: ").append(size).append("</div>")
                                .append("</td>")
                                .append("<td style=\"padding: 12px 8px; font-size: 13px; text-align: center; color: #444;\">").append(qty).append("</td>")
                                .append("<td style=\"padding: 12px 8px; font-size: 13px; text-align: right; font-family: monospace; color: #444;\">Rs. ").append(String.format("%,.2f", price)).append("</td>")
                                .append("<td style=\"padding: 12px 8px; font-size: 13px; text-align: right; font-family: monospace; font-weight: 700; color: #111;\">Rs. ").append(String.format("%,.2f", lineTotal)).append("</td>")
                                .append("</tr>");
                    }
                }

                String formattedTotal = totalAmount != null ? "Rs. " + String.format("%,.2f", totalAmount) : "Rs. 0.00";
                String clientName = customerName != null && !customerName.isEmpty() ? customerName : "Valued Client";
                String payMethod = paymentMethod != null && !paymentMethod.isEmpty() ? paymentMethod : "CREDIT CARD (AUTHORIZED)";

                String html = "<div style=\"font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; max-width: 640px; margin: 0 auto; background: #ffffff; border: 1px solid #e0e0e0; border-radius: 8px; overflow: hidden;\">"
                        + "<div style=\"background: #0a0a0c; padding: 28px 36px; color: #ffffff;\">"
                        + "<div style=\"font-size: 11px; letter-spacing: 2px; text-transform: uppercase; color: #888888; margin-bottom: 4px;\">Order Confirmation & Official Invoice</div>"
                        + "<h1 style=\"margin: 0; font-size: 22px; letter-spacing: 1.5px; font-weight: 800;\">VORTEX TECHNICAL APPAREL</h1>"
                        + "</div>"
                        + "<div style=\"padding: 32px 36px;\">"
                        + "<div style=\"margin-bottom: 24px; padding-bottom: 20px; border-bottom: 1px solid #eaeaea;\">"
                        + "<h2 style=\"margin: 0 0 8px 0; font-size: 16px; color: #111;\">Thank you for your order, " + clientName + ".</h2>"
                        + "<p style=\"margin: 0; font-size: 13px; color: #555; line-height: 1.5;\">Your transaction has been authorized and queued for priority dispatch at our fulfillment center.</p>"
                        + "</div>"
                        + "<table style=\"width: 100%; margin-bottom: 24px; font-size: 12px; color: #444;\">"
                        + "<tr>"
                        + "<td style=\"padding: 4px 0;\"><strong>Invoice Reference:</strong> <span style=\"font-family: monospace;\">" + orderNo + "</span></td>"
                        + "<td style=\"padding: 4px 0; text-align: right;\"><strong>Date:</strong> " + orderDate + "</td>"
                        + "</tr>"
                        + "<tr>"
                        + "<td style=\"padding: 4px 0;\"><strong>Tracking Manifest:</strong> <span style=\"font-family: monospace; color: #0284c7; font-weight: 700;\">" + trackingCode + "</span></td>"
                        + "<td style=\"padding: 4px 0; text-align: right;\"><strong>Payment:</strong> " + payMethod + "</td>"
                        + "</tr>"
                        + "<tr>"
                        + "<td colspan=\"2\" style=\"padding: 6px 0;\"><strong>Delivery Destination:</strong> " + deliveryAddress + "</td>"
                        + "</tr>"
                        + "</table>"
                        + "<table style=\"width: 100%; border-collapse: collapse; margin-bottom: 24px;\">"
                        + "<thead>"
                        + "<tr style=\"background: #f8f8f8; border-bottom: 2px solid #e0e0e0;\">"
                        + "<th style=\"padding: 10px 8px; text-align: left; font-size: 11px; text-transform: uppercase; letter-spacing: 1px; color: #555;\">Item</th>"
                        + "<th style=\"padding: 10px 8px; text-align: center; font-size: 11px; text-transform: uppercase; letter-spacing: 1px; color: #555;\">Qty</th>"
                        + "<th style=\"padding: 10px 8px; text-align: right; font-size: 11px; text-transform: uppercase; letter-spacing: 1px; color: #555;\">Rate</th>"
                        + "<th style=\"padding: 10px 8px; text-align: right; font-size: 11px; text-transform: uppercase; letter-spacing: 1px; color: #555;\">Total</th>"
                        + "</tr>"
                        + "</thead>"
                        + "<tbody>"
                        + itemsHtml.toString()
                        + "</tbody>"
                        + "</table>"
                        + "<div style=\"background: #fafafa; padding: 16px 20px; border-radius: 6px; margin-bottom: 24px;\">"
                        + "<table style=\"width: 100%; font-size: 13px;\">"
                        + "<tr>"
                        + "<td style=\"color: #666; padding: 4px 0;\">Subtotal</td>"
                        + "<td style=\"text-align: right; font-family: monospace; padding: 4px 0;\">" + formattedTotal + "</td>"
                        + "</tr>"
                        + "<tr>"
                        + "<td style=\"color: #666; padding: 4px 0;\">Express Priority Courier</td>"
                        + "<td style=\"text-align: right; font-family: monospace; color: #16a34a; font-weight: 700; padding: 4px 0;\">FREE (Complimentary)</td>"
                        + "</tr>"
                        + "<tr style=\"font-size: 15px; font-weight: 800; border-top: 1px solid #eaeaea;\">"
                        + "<td style=\"padding: 8px 0 0 0; color: #111;\">Grand Total Settled</td>"
                        + "<td style=\"text-align: right; font-family: monospace; color: #111; padding: 8px 0 0 0;\">" + formattedTotal + "</td>"
                        + "</tr>"
                        + "</table>"
                        + "</div>"
                        + "<p style=\"font-size: 12px; color: #888888; line-height: 1.6; margin: 0;\">You can monitor live consignment updates at any time by accessing your VORTEX Order Tracking portal with your tracking reference.</p>"
                        + "</div>"
                        + "<div style=\"background: #0a0a0c; padding: 20px 36px; color: #888888; font-size: 11px; text-align: center;\">"
                        + "<div style=\"color: #ffffff; font-weight: 700; letter-spacing: 1px; margin-bottom: 4px;\">VORTEX TECHNICAL APPAREL</div>"
                        + "&copy; 2026 VORTEX. All rights reserved. Automated invoice notification.</div>"
                        + "</div>";

                message.setContent(html, "text/html; charset=utf-8");
                Transport.send(message);
            } catch (Exception e) {
                System.err.println("SMTP invoice dispatch exception: " + e.getMessage());
            }
        }).start();
    }
}
