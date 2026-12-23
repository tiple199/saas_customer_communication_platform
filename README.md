# SaaS Customer Communication Platform (Backend)

Nền tảng giao tiếp và chăm sóc khách hàng đa doanh nghiệp (**Multi-tenant SaaS**), tích hợp **Live Chat Widget**, **Trợ lý AI RAG** (Google Gemini) kết hợp **chuyển giao nhân viên (Human Handoff)**, **Chat nội bộ realtime** và **quản lý gói cước / thanh toán VietQR SePay**.

---

## 1. Công nghệ sử dụng

- **Ngôn ngữ & Framework**: Java 25, Spring Boot 4.1.1, Maven Wrapper (`mvnw`)
- **Cơ sở dữ liệu**: MySQL 8, Spring Data JPA / Hibernate
- **Bảo mật & Multi-tenant**: Spring Security, OAuth2 Resource Server (JWT HS256 + HttpOnly Refresh Token Cookie), `TenantFilter` + `TenantContext`
- **Realtime**: Spring WebSocket + STOMP (`/ws`)
- **AI & Xử lý tài liệu**: Google Gemini API (`gemini-embedding-001`, `gemini-3.1-flash-lite`), Apache PDFBox 3, Apache POI 5
- **Thanh toán & Email**: SePay VietQR & Webhook, Spring Boot Mail (SMTP TLS)

---

## 2. Tính năng chính

- **Đa doanh nghiệp (Multi-tenant)**: Quản lý công ty, chuyển đổi công ty hoạt động, phân quyền theo vai trò (`OWNER` / `ADMIN` / `STAFF`), mời thành viên qua Email xác nhận (token 48h).
- **Kênh giao tiếp & Live Chat Widget**: Tạo kênh nhúng website (kiểm soát `allowedDomains`), khách hàng chat ẩn danh qua Widget và tự động khôi phục phiên.
- **Cơ sở tri thức (Knowledge Base) & AI RAG**: Tải lên tài liệu (`.pdf`, `.docx`, `.doc`, `.txt`, `.md`, `.csv`, `.json`), tự động bóc tách chữ, cắt đoạn (`TextChunker`), tạo vector embedding, tìm kiếm ngữ nghĩa (Cosine Similarity) và tự động chuyển giao sang nhân viên khi thiếu tri thức hoặc khách yêu cầu.
- **Hộp thư CSKH & Chat nội bộ realtime**: Nhắn tin 2 chiều realtime giữa Khách hàng – AI – Nhân viên và phòng chat nội bộ (`DIRECT` 1-1 / `GROUP`, đếm số tin chưa đọc).
- **Gói cước & Thanh toán**: Gói dịch vụ (`Starter`, `Pro`, `Enterprise`), kiểm soát hạn mức tài nguyên (thành viên, kênh, dung lượng, AI quota), tính bù trừ khi nâng cấp (Proration), gia hạn, hạ cấp và tự động xử lý hết hạn theo lịch (Cron Scheduler).
- **Quản trị hệ thống (Super Admin)**: Quản lý người dùng, doanh nghiệp (`ACTIVE` / `INACTIVE` / `SUSPENDED`), gói cước, đăng ký và lịch sử thanh toán.

---

## 3. Yêu cầu môi trường

- **JDK**: 25+
- **MySQL**: 8.0+
- **Maven**: Dùng sẵn Maven Wrapper (`./mvnw` hoặc `.\mvnw.cmd`)

---

## 4. Cài đặt & Chạy dự án

### Bước 1: Tạo file cấu hình
Sao chép file mẫu và điền thông tin môi trường của bạn:

```bash
cp src/main/resources/application.yaml.example src/main/resources/application.yaml
```

Cập nhật các cấu hình trong `src/main/resources/application.yaml`:
- `spring.datasource.*`: Kết nối MySQL (`saas_communication_db`)
- `jwt.secret-key`: Khóa bí mật JWT (tối thiểu 256-bit)
- `gemini.api-key`: API Key lấy từ Google AI Studio
- `spring.mail.*`: Tài khoản SMTP gửi email mời thành viên
- `payment.gateway.sepay.*`: Thông tin tài khoản & Webhook Secret SePay (nếu dùng thanh toán thật)

> **Lưu ý**: File `application.yaml` đã được đưa vào `.gitignore` để không lộ thông tin nhạy cảm.

### Bước 2: Chạy ứng dụng

- **Windows (PowerShell / CMD)**:
  ```powershell
  .\mvnw.cmd spring-boot:run
  ```
- **Linux / macOS**:
  ```bash
  ./mvnw spring-boot:run
  ```

Server mặc định chạy tại: `http://localhost:8080`

### Bước 3: Chạy kiểm thử (Tests)

```powershell
.\mvnw.cmd test
```

---

## 5. Cấu trúc thư mục chính

```text
src/main/java/vn/lnt/saas_customer_communication_platform/
├── common/         # Lưu trữ file (FileStorageService) và tiện ích dùng chung
├── config/         # Security, JWT, WebSocket, TenantFilter, DataInitializer
├── security/       # CustomUserDetails, CustomUserDetailsService
├── dto/            # ApiResponse, PageResponse chuẩn
├── exception/      # GlobalExceptionHandler và các custom exception
└── feature/        # Tổ chức theo Package-by-Feature
    ├── auth/           # Đăng ký, đăng nhập, refresh token
    ├── company/        # Doanh nghiệp, thành viên, lời mời qua Email
    ├── channel/        # Kênh giao tiếp & cấu hình Widget
    ├── widget/         # API công khai cho khung chat Widget
    ├── conversation/   # Hội thoại khách hàng, tin nhắn, AI Handoff
    ├── chatroom/       # Phòng chat nội bộ (DIRECT / GROUP)
    ├── knowledgebase/  # Cơ sở tri thức, Parser, TextChunker, Embedding, RAG, LLM
    ├── subscription/   # Gói cước, hạn mức, thanh toán SePay, Scheduler hết hạn
    └── superadmin/     # Quản trị toàn hệ thống
```
