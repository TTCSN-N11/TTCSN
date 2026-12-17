# Batch từ tập test seed 42

## Dùng ngay

1. Đăng nhập bác sĩ `son@gmail.com` (admin không có chức năng Batch upload).
2. Mở Batch upload và chọn `batch_test_seed42_78_valid.csv`.
3. File có 78 dòng, dùng hồ sơ thử nghiệm `BATCH_TEST_SEED42`, patientId=1, thuộc tài khoản bác sĩ trên. Mỗi dòng tạo một dự đoán riêng trong cùng hồ sơ thử nghiệm này.
4. Đối chiếu với `batch_test_seed42_expected.csv`: 48 nhãn CKD_RISK và 30 nhãn NORMAL. Kết quả này là đối chiếu dữ liệu nghiên cứu, không phải thông tin của một bệnh nhân thực.

## Kiểm tra xử lý lỗi từng dòng

Dùng `batch_test_seed42_80_mixed.csv` để thử toàn bộ 80 mẫu test gốc. Dự kiến 78 dòng hợp lệ và 2 dòng bị từ chối bởi kiểm tra đầu vào:

- Dòng CSV 39 (vị trí test 38, chỉ mục dữ liệu gốc 61): pot=39.0.
- Dòng CSV 77 (vị trí test 76, chỉ mục dữ liệu gốc 128): pot=47.0.

Hai giá trị này vượt giới hạn tiếp nhận pot=[1,10] hiện tại của ứng dụng. Các giá trị được giữ nguyên; không cắt ngưỡng hoặc sửa dữ liệu để làm cho dòng hợp lệ.

## Nguồn và định dạng

Tái dựng đúng 80 mẫu theo `split.testIndices` trong `ai-service/app/models/best_model.metrics.json`: test_size=0.2, random_state=42, stratify=y. Đã kiểm tra SHA-256 của dữ liệu huấn luyện khớp metadata mô hình.

File tải lên chỉ chứa patientId và 13 đầu vào; nhãn Class nằm riêng trong tệp đối chiếu. Rbc được đổi từ 0/1 sang abnormal/normal; Htn từ 0/1 sang no/yes; Al/Su được ghi dạng số nguyên. Các giá trị xét nghiệm còn lại giữ nguyên. Header dùng wc/rc theo hợp đồng API.

Nếu dùng tài khoản bác sĩ khác hoặc database khác, phải thay cột patientId bằng ID hồ sơ do tài khoản đó sở hữu. Hai file chỉ hỗ trợ thử nghiệm trên hồ sơ đã nêu. Việc tải lên sẽ tạo lịch sử dự đoán.

## Tệp có nhãn đối chiếu để đo Accuracy

- `data_test.csv`: 78 mẫu hợp lệ, thêm Class bằng CKD/No CKD.
- `batch_test_seed42_80_labeled.csv`: đủ 80 mẫu, có nhãn; 2 mẫu Kali ngoài giới hạn vẫn bị từ chối.

Ứng dụng nhận Class tùy chọn (0/1 hoặc No CKD/CKD) chỉ để đối chiếu sau dự đoán; không đưa nhãn này vào đầu vào AI. Accuracy mỗi dòng bằng 100% khi khớp nhãn, 0% khi khác; N/A khi thiếu nhãn hoặc dự đoán lỗi. Accuracy chung chỉ tính trên các dòng có nhãn và dự đoán thành công. Đây không phải xác suất hoặc độ tin cậy của một dự đoán. Hai tệp cũ không có Class vẫn tải lên được và hiển thị Accuracy=N/A.
