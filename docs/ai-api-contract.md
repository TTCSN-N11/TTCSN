# Hợp đồng API AI

Backend gửi dữ liệu lâm sàng đến `POST {AI_API_URL}{AI_API_PATH}` dưới dạng JSON. Đường dẫn mặc định là `/predict`. Nếu có `AI_API_KEY`, backend gửi khóa qua header `Authorization: Bearer <key>`.

FastAPI yêu cầu đủ 13 trường theo `ai-service/training/data/new_model.csv`. `Class` là nhãn huấn luyện.

| Cột huấn luyện | Key HTTP | Kiểu / đơn vị |
|---|---|---|
| Bp | bp | Huyết áp tâm trương, mmHg |
| Sg | sg | Một trong 1.005, 1.010, 1.015, 1.020, 1.025 |
| Al | al | Số nguyên 0–5 |
| Su | su | Số nguyên 0–5 |
| Rbc | rbc | `normal` hoặc `abnormal` |
| Bu | bu | Urê máu, mg/dL |
| Sc | sc | Creatinine huyết thanh, mg/dL |
| Sod | sod | Natri, mEq/L |
| Pot | pot | Kali, mEq/L |
| Hemo | hemo | Hemoglobin, g/dL |
| Wbcc | wc | Số bạch cầu, cells/cumm |
| Rbcc | rc | Số hồng cầu, triệu/cmm |
| Htn | htn | `yes` hoặc `no` |

API nhận `wbcc` thay `wc` và `rbcc` thay `rc`. Dùng một tên cho mỗi trường. Backend gửi tên chuẩn `wc` và `rc`. `patientId` dùng tại backend để liên kết bản ghi và nằm ngoài payload gửi AI.

FastAPI gọi `model.predict()` và trả một nhãn. Nhãn số `1` tương ứng `CKD_RISK`, nhãn số `0` tương ứng `NORMAL`.

```json
{"outcome":"CKD_RISK"}
```

`GET /api/predictions/inputs` công bố 13 trường bắt buộc cho client của backend. CSV/XLSX dùng `patientId` và 13 cột lâm sàng. Mỗi dòng thiếu giá trị trả lỗi riêng. FastAPI trả HTTP 422 cho trường thiếu, không hợp lệ hoặc ngoài hợp đồng. Backend trả HTTP 503 và không lưu bản ghi dự đoán khi AI lỗi, hết thời gian chờ hoặc trả nhãn không hợp lệ. Trong batch, dòng đó trả lỗi riêng; các dòng thành công vẫn lưu độc lập. Thời gian chờ mặc định là 300 ms để kết nối và 1.500 ms để nhận phản hồi.

Mô hình mặc định: `app/models/best_model.pkl`, Pipeline imbalanced-learn gồm điền khuyết, SMOTE và Random Forest. API ứng dụng vẫn yêu cầu đủ 13 chỉ số và chỉ trả nhãn. `GET /health` trả trạng thái cùng `modelVersion` khi mô hình nạp được; nếu chưa nạp được thì trả 503.
