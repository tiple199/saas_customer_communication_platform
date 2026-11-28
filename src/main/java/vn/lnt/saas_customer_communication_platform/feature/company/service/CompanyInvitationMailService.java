package vn.lnt.saas_customer_communication_platform.feature.company.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberRole;

@Service
public class CompanyInvitationMailService {

    private static final Logger log = LoggerFactory.getLogger(CompanyInvitationMailService.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    public CompanyInvitationMailService(@Autowired(required = false) JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public String buildAcceptUrl(String token) {
        String base = (frontendUrl != null && !frontendUrl.isBlank()) ? frontendUrl.replaceAll("/+$", "")
                : "http://localhost:3000";
        return base + "/invitations/accept?token=" + token;
    }

    public void sendInvitationEmail(
            String toEmail,
            String recipientName,
            String companyName,
            String inviterName,
            CompanyMemberRole role,
            String token) {

        String acceptUrl = buildAcceptUrl(token);
        log.info("[Company Invitation] Link xác nhận lời mời cho {} vào công ty '{}': {}", toEmail, companyName,
                acceptUrl);

        if (mailSender == null || mailUsername == null || mailUsername.isBlank()
                || mailPassword == null || mailPassword.isBlank()) {
            log.warn(
                    "[Company Invitation] Chưa cấu hình spring.mail.username / password trong application.yaml. Bỏ qua gửi SMTP, dùng link ở log phía trên để test.");
            return;
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(mailUsername);
            helper.setTo(toEmail);
            helper.setSubject("Lời mời tham gia công ty " + companyName);

            String safeName = (recipientName != null && !recipientName.isBlank()) ? recipientName : toEmail;
            String safeInviter = (inviterName != null && !inviterName.isBlank()) ? inviterName : "Quản trị viên";
            String roleLabel = role != null ? role.name() : "STAFF";

            String html = "<div style='font-family: Arial, sans-serif; max-width: 560px; margin: 0 auto; padding: 24px; border: 1px solid #e2e8f0; border-radius: 12px;'>"
                    + "<h2 style='color: #0f172a; margin-top: 0;'>Lời mời tham gia không gian làm việc</h2>"
                    + "<p style='color: #334155; font-size: 14px; line-height: 1.6;'>Xin chào <strong>" + safeName
                    + "</strong>,</p>"
                    + "<p style='color: #334155; font-size: 14px; line-height: 1.6;'>"
                    + "<strong>" + safeInviter + "</strong> đã mời bạn tham gia công ty <strong>" + companyName
                    + "</strong> với vai trò <strong>" + roleLabel + "</strong>."
                    + "</p>"
                    + "<div style='margin: 24px 0; text-align: center;'>"
                    + "<a href='" + acceptUrl
                    + "' style='display: inline-block; padding: 12px 24px; background-color: #1677ff; color: #ffffff; text-decoration: none; border-radius: 8px; font-weight: 600; font-size: 14px;'>"
                    + "Xác nhận tham gia công ty"
                    + "</a>"
                    + "</div>"
                    + "<p style='color: #64748b; font-size: 12px; line-height: 1.5;'>Link xác nhận có hiệu lực trong vòng 48 giờ. Nếu bạn không mong muốn tham gia, bạn có thể bỏ qua email này hoặc bấm từ chối trên trang xác nhận.</p>"
                    + "<p style='color: #94a3b8; font-size: 11px; word-break: break-all;'>Hoặc mở đường dẫn: "
                    + acceptUrl + "</p>"
                    + "</div>";

            helper.setText(html, true);
            mailSender.send(mimeMessage);
            log.info("[Company Invitation] Đã gửi email mời tham gia công ty '{}' thành công tới {}", companyName,
                    toEmail);
        } catch (Exception e) {
            log.error("[Company Invitation] Gửi email tới {} thất bại: {}", toEmail, e.getMessage(), e);
        }
    }
}
