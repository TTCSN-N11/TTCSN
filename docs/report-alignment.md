# Các mục đã sửa theo báo cáo — 2026-12-17

Phạm vi: các mục 5, 6, 8, 9, 10 trong đối chiếu báo cáo. Giữ nguyên các mục 1–4 và 7 theo chỉ đạo.

| Mục | Hành vi sau sửa |
|---|---|
| 5 — Xác thực | Đăng ký cần mật khẩu tối thiểu 8 ký tự, gồm chữ hoa và chữ số. Sai mật khẩu 5 lần khóa đăng nhập 15 phút. Bộ đếm được commit dù trả lỗi; đăng nhập đúng xóa bộ đếm. Khóa do admin vẫn độc lập. |
| 6 — Lỗi AI | Áp dụng UC03 A3: HTTP 503, không lưu dự đoán. Biểu mẫu giữ dữ liệu để thử lại. Batch trả lỗi riêng cho dòng gặp sự cố; các dòng khác độc lập. Bản ghi FAILED cũ được giữ. |
| 8 — Lịch sử/báo cáo | Lọc theo thời gian [from, to), mã hồ sơ chính xác, nhãn và trạng thái; giữ patientId. Thống kê và xuất CSV dùng cùng bộ lọc/quyền. Thống kê cho bác sĩ/admin, mặc định 30 ngày, có biểu đồ phân bố nhãn và hoạt động theo ngày; lịch sử chọn được kích thước trang. Chi tiết có in/lưu PDF; batch có xuất CSV. |
| 9 — Health Check | /api/admin/health kiểm tra SELECT 1 và AI /health, có timeout; trả UP/DEGRADED/DOWN, thời điểm và thời gian phản hồi. UI tự cập nhật mỗi 30 giây. |
| 10 — Triển khai/mô hình | Compose có MySQL, backend, AI, frontend. Pipeline best_model.pkl được sinh lại bằng script theo notebook, kèm kết quả đánh giá, phiên bản thư viện, chỉ mục test và SHA-256. |

## Kiểm chứng

- Backend: Maven verify đạt 19 bài kiểm thử. Có kiểm thử migration giữ dữ liệu, mốc lần sai thứ 5, hết hạn khóa, lỗi AI không lưu, batch hỗn hợp, quyền lọc/xuất và timeout Health Check.
- AI: 24 bài kiểm thử đạt, gồm nạp artifact Pipeline thật và đối chiếu F1/ROC-AUC/ma trận nhầm lẫn trên tập test đã lưu.
- Frontend: lint, build và 2 tệp kiểm thử đạt. Kiểm tra trình duyệt với backend H2 và mô hình thật: lọc lịch sử, tải CSV, tạo PDF, thống kê ở chiều rộng 390 px và Health Check admin.
- Mô hình: CV F1-macro 0,989850922; 80 mẫu test có ma trận [[30, 0], [0, 50]], các chỉ số trong best_model.metrics.json được tính lại từ lần huấn luyện này.
- Tắt AI thật: API trả 503, số bản ghi không tăng, Health Check chuyển DEGRADED; trình duyệt giữ các chỉ số đã nhập và hiển thị lỗi.
- Compose: cấu hình hợp lệ qua docker compose config. Chưa build/chạy các container hoặc kiểm thử MySQL vì Docker daemon không hoạt động tại thời điểm kiểm tra.

Báo cáo Word chưa được chỉnh sửa. Trong báo cáo vẫn còn đoạn mô tả lưu FAILED trái với UC03; thay đổi code ở mục 6 đã chọn luồng UC03 theo chỉ đạo sửa dự án theo báo cáo.
