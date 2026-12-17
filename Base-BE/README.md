# Backend hỗ trợ sàng lọc CKD

Entry point duy nhất: `src/main/java/org/hit/renalinsight/RenalInsightApplication.java`.
Mã nằm trực tiếp trong package `org.hit.renalinsight`, chia theo cấu trúc `controller`, `service`, `repository`, `domain/entity`, `domain/dto`, `security`, `config`, `exception`, `util`, `base`.

Xem hướng dẫn chạy toàn bộ dự án ở [README gốc](../README.md), phạm vi ở [requirements](../docs/requirements.md), và hợp đồng AI ở [ai-api-contract](../docs/ai-api-contract.md).

- Chạy thử H2: `bash mvnw spring-boot:run -Dspring-boot.run.profiles=local`.
- Chạy MySQL: cấu hình `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `JWT_SECRET`, database và chạy `bash mvnw spring-boot:run`.
- Swagger: http://localhost:8080/swagger-ui/index.html.
- Kiểm tra: `bash mvnw clean verify`.

Hai role hệ thống: ADMIN và USER. USER có userType DOCTOR/PATIENT; đăng ký bác sĩ phải chờ admin duyệt. Không có SHAP/LIME hoặc đánh giá eGFR/giai đoạn bệnh.
