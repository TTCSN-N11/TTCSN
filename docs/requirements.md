# Phạm vi đã triển khai theo mô tả

Yêu cầu trực tiếp của người dùng được ưu tiên hơn các ví dụ công nghệ trong tài liệu: backend Java Spring Boot trong package `org.hit.renalinsight`, MySQL, frontend HTML/CSS/JavaScript, mô hình AI được bên khác cung cấp qua API.

| Mục | Hệ thống thực hiện |
|---|---|
| Tài khoản | ADMIN duy nhất từ cấu hình, USER gồm PATIENT/DOCTOR, bác sĩ chờ admin duyệt |
| Bác sĩ | Tạo hồ sơ ẩn danh, liên kết tài khoản bệnh nhân, dự đoán đơn, CSV/XLSX, đọc lịch sử và thông số xét nghiệm |
| Bệnh nhân | Tự đánh giá, xem lịch sử cá nhân và hồ sơ bác sĩ liên kết, đọc hướng dẫn trao đổi với bác sĩ |
| Quản trị | Duyệt/từ chối bác sĩ, khóa/mở, đổi loại tài khoản, thống kê sử dụng và tỷ lệ nhãn nguy cơ trên các kết quả thành công |
| Dữ liệu | Dự đoán đơn và hàng loạt yêu cầu đúng 13 chỉ số theo các cột đầu vào của `new_model.csv` |
| AI | POST dữ liệu lâm sàng đã tách định danh, nhận một nhãn phân loại từ `model.predict()`, trả 503 và không lưu dự đoán nếu dịch vụ không sẵn sàng |
| Báo cáo | Nhãn nguy cơ CKD hoặc nguy cơ thấp, thông số đã gửi, thời gian, tuyên bố hỗ trợ sàng lọc; in/lưu PDF và xuất CSV |
| Phân quyền | Bác sĩ chỉ ghi vào hồ sơ mình tạo; bệnh nhân chỉ ghi vào hồ sơ cá nhân và được đọc hồ sơ liên kết |
| Nghiên cứu ML | Thu thập dữ liệu, imputation, mã hóa, chuẩn hóa, SMOTE, huấn luyện/so sánh, recall/precision/F1/specificity/ROC-AUC do nhóm AI thực hiện; backend không báo số liệu chưa được đo |
| Loại khỏi phạm vi theo yêu cầu | SHAP/LIME, waterfall/force plot, eGFR và phân giai đoạn CKD 1–5 |

`new_model.csv` có 13 cột đầu vào và cột nhãn `Class`. Giao diện ghi đơn vị, giới hạn nhập liệu và ví dụ khoảng tham chiếu lâm sàng có nguồn MedlinePlus. Các ví dụ theo giới tính/tuổi không phải mục tiêu cá nhân; phải đối chiếu phiếu xét nghiệm của cơ sở và không coi giới hạn nhập liệu là khoảng bình thường. Nguồn được ghi ở docs/clinical-references.md.

Mục tiêu độ trễ dưới 2 giây là mục tiêu cần đo với mô hình thật, không phải số đo đã được xác nhận. MySQL là database triển khai; H2 ở chế độ MySQL dùng cho demo/test. Cần kiểm tra trên MySQL và mô hình thật trước khi sử dụng thực tế.

## Điều chỉnh theo báo cáo — 2026-12-17

- Mật khẩu đăng ký tối thiểu 8 ký tự, có chữ hoa và chữ số; sai 5 lần khóa đăng nhập 15 phút, lưu bộ đếm dù phản hồi lỗi.
- Lỗi AI ở dự đoán đơn: trả HTTP 503, không tạo bản ghi dự đoán; batch giữ kết quả/lỗi riêng từng dòng.
- Lịch sử/thống kê/xuất dùng chung khoảng thời gian [from, to), mã hồ sơ, nhãn và trạng thái; luôn áp dụng quyền truy cập.
- Health Check admin kiểm tra DB và AI thật, có timeout; trạng thái tổng hợp UP/DEGRADED/DOWN.
- Docker Compose chạy MySQL, Spring Boot, FastAPI và frontend. Pipeline mô hình có script tái lập và kiểm thử artifact thật.
- Giữ nguyên 13 trường bắt buộc, nhãn đầu ra, giới hạn đầu vào, luồng duyệt bác sĩ và batch độc lập từng dòng.
