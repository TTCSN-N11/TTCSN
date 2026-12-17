# Renal Insight — Hệ thống hỗ trợ sàng lọc nguy cơ bệnh thận

Dự án gồm một backend Spring Boot Java 17 trong `Base-BE`, frontend HTML/CSS/JavaScript thuần trong `frontend`, và một dịch vụ AI do nhóm mô hình cung cấp qua HTTP. Toàn bộ backend nằm dưới `org.hit.renalinsight`, chia theo các layer của project base.

Đã triển khai: đăng ký/đăng nhập, bác sĩ chờ admin duyệt, bệnh nhân tự đánh giá, hồ sơ bệnh nhân được bác sĩ tạo và liên kết, 13 chỉ số lâm sàng, dự đoán đơn, CSV/XLSX, kết quả/lịch sử và quản trị/thống kê. Có lọc lịch sử theo thời gian, mã hồ sơ, kết quả/trạng thái, xuất CSV, in chi tiết để lưu PDF và Health Check admin. **Không triển khai SHAP/LIME, eGFR hoặc phân giai đoạn CKD.**

## Chạy thử nhanh với H2 và mô hình đi kèm

Cần JDK 17 và Python 3.12. Từ thư mục gốc, cài và chạy dịch vụ AI trong một terminal:

```bash
cd ai-service
python3.12 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
.venv/bin/python -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

Trên Windows, chạy `py -3.12 -m venv .venv` và `.venv\Scripts\python.exe -m pip install -r requirements.txt` trong `ai-service`, rồi `.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000`. Mở terminal khác trong `Base-BE` và chạy `mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local`. Nếu dịch vụ AI dùng API key, đặt cùng giá trị `AI_API_KEY` cho backend.

Trên Linux hoặc macOS, mở terminal khác trong `Base-BE`:

```bash
bash mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Profile `local` chỉ lắng nghe `127.0.0.1`, dùng H2 và Flyway; dữ liệu mất khi dừng backend. Admin demo: `admin@renal.local` / `local-admin-12345`. Không dùng mật khẩu demo cho triển khai công khai.

Mở terminal khác trong `frontend`, chọn một cách chạy:

```bash
npm run dev
```

Hoặc nếu máy có Python 3:

```bash
cd src
python3 -m http.server 5173 --bind localhost
```

Mở **http://localhost:5173**. Swagger: **http://localhost:8080/swagger-ui/index.html**. Không mở HTML bằng `file://`. Backend không được nhúng frontend; hai thư mục vẫn nằm cùng cấp theo yêu cầu.

## Kiểm thử các vai trò

1. Chọn Create one trên trang đăng nhập; đăng ký Patient để sử dụng ngay.
2. Đăng ký một tài khoản khác với lựa chọn Doctor. Tài khoản này chưa có token và chưa thể đăng nhập.
3. Đăng nhập admin. Vào Accounts và chọn Approve doctor. Reject application chuyển tài khoản về bệnh nhân và kích hoạt nó.
4. Đăng nhập bác sĩ, tạo Patient record bằng mã ẩn danh. Có thể nhập Account ID của bệnh nhân để bệnh nhân xem hồ sơ; ID hiển thị trong thanh tài khoản của bệnh nhân.
5. Bác sĩ chỉ dự đoán trên hồ sơ do mình tạo. Bệnh nhân được dự đoán trên hồ sơ tự đánh giá, được đọc hồ sơ bác sĩ liên kết nhưng không sửa hoặc dự đoán vào đó.
6. Điền đủ 13 chỉ số trên biểu mẫu. Mô hình trả một nhãn phân loại để hiển thị và lưu vào lịch sử.

## Chạy với MySQL để lưu dữ liệu

Nếu chỉ cần MySQL bằng Docker, đặt `MYSQL_ROOT_PASSWORD` trong `.env` tại thư mục gốc rồi chạy:

```bash
docker compose up -d mysql
```

MySQL mặc định: `localhost:3306`, database `ckd_screening`, user/password `ckd`/`ckd`. Đặt các biến môi trường trong IntelliJ Run → Edit Configurations → Environment variables hoặc export trong terminal:

```bash
export ADMIN_EMAIL='admin@renal.local'
export ADMIN_PASSWORD='your-own-admin-password'
export JWT_SECRET='your-own-long-random-secret-at-least-32-characters'
export DB_USERNAME='ckd'
export DB_PASSWORD='ckd'
```

Nếu database ở máy khác, đặt `DB_URL`. Mẫu nằm trong `.env.example`. Spring Boot không tự đọc file `.env`; file đó chỉ là danh sách cấu hình mẫu. Bỏ profile `local` và chạy `bash mvnw spring-boot:run`. Flyway áp dụng migration tăng dần; không sửa file migration đã được áp dụng, không cần xóa database. V2 liên kết các dự đoán cũ với hồ sơ cá nhân và gán tài khoản USER cũ thành bệnh nhân.

Chỉ có một admin, được tạo từ `ADMIN_EMAIL`/`ADMIN_PASSWORD` khi khởi động lần đầu. Public registration luôn là USER; gửi trường role=ADMIN không cấp quyền. Thay ADMIN_PASSWORD không tự đổi mật khẩu admin đã có. ADMIN_EMAIL phải khớp tài khoản admin hiện tại. Khóa tài khoản có hiệu lực với cả token đã cấp vì backend kiểm tra trạng thái tài khoản ở mỗi request.

## Kết nối AI

Cấu hình trong `Base-BE/src/main/resources/application.yml` qua biến môi trường:

```bash
export AI_API_URL='http://localhost:8000'
export AI_API_PATH='/predict'
export AI_API_KEY='key-if-required'
```

Profile Spring `local` mặc định kết nối FastAPI tại `http://127.0.0.1:8000`. Mọi cấu hình đều dùng 13 chỉ số từ `ai-service/training/data/new_model.csv` và một nhãn dự đoán. Khởi động lại backend sau khi đổi địa chỉ hoặc API key. Xem [hợp đồng API AI](docs/ai-api-contract.md).

Khi AI chưa chạy, hết thời gian chờ hoặc trả nhãn không hợp lệ, backend trả HTTP 503 với thông báo “Chưa thể dự đoán, vui lòng thử lại sau” và không lưu bản ghi dự đoán. Giao diện giữ biểu mẫu để người dùng thử lại. Các bản ghi `FAILED` cũ vẫn đọc được. Không tự động gửi lại POST để tránh tạo bản ghi trùng.

Mục tiêu phản hồi dự đoán đơn dưới hai giây phụ thuộc cả AI và database; chưa có đo tải để khẳng định SLA. Mặc định timeout kết nối AI 300 ms, chờ phản hồi 1500 ms; chỉnh qua `AI_CONNECT_TIMEOUT_MS`/`AI_READ_TIMEOUT_MS`. Batch xử lý tuần tự nên tổng thời gian tăng theo số dòng.

## CSV / XLSX

Chỉ bác sĩ dùng Batch upload. File tối đa 5.000.000 byte, 1.000 dòng dữ liệu. Header bắt buộc có `patientId` là ID hồ sơ do bác sĩ tạo. Mỗi dòng cần đủ 13 giá trị theo biểu mẫu. Chấp nhận `wbcc` thay `wc`, `rbcc` thay `rc`, nhưng không dùng đồng thời cả tên và alias trong một file. CSV hỗ trợ giá trị có dấu nháy. XLSX đọc sheet đầu tiên. Mỗi dòng trả kết quả hoặc lỗi riêng, các dòng thành công được lưu độc lập. Dòng gặp lỗi AI trả lỗi trong kết quả batch và không được lưu; không làm mất các dòng thành công. Có thể xuất bảng kết quả batch thành CSV.

Tải mẫu CSV từ giao diện hoặc dùng `frontend/src/sample-patients.csv`. Mẫu chứa `patientId` và 13 tên cột lâm sàng.

## Cấu hình frontend

Backend mặc định `http://localhost:8080/api`; URL đặt trong `frontend/src/api/client.js` (hoặc khai báo `window.RENAL_API_URL` trước khi tải ứng dụng). Nếu đổi frontend origin, đặt `FRONTEND_ORIGIN` đúng scheme/host/port và khởi động lại backend. Mặc định `http://localhost:5173`.

Token lưu trong sessionStorage của tab, xóa khi đăng xuất/đóng tab hoặc nhận 401. Thông tin mật khẩu không được lưu trong frontend. Hồ sơ dùng mã ẩn danh; quyền truy cập được kiểm tra ở backend. Các biện pháp này không đồng nghĩa chứng nhận tuân thủ HIPAA/GDPR.

## Kiểm tra và đóng gói

```bash
cd Base-BE
bash mvnw clean verify
```

```bash
cd frontend
npm run lint
npm run build
npm run test
```

Frontend build nằm trong `frontend/dist`. Maven Wrapper và dependencies cần mạng lần đầu nếu chưa có cache. Khi nén bàn giao, giữ `Base-BE/src`, `Base-BE/pom.xml`, `Base-BE/.mvn`, hai file wrapper, frontend source/scripts/package.json, docs và README. Bỏ target, node_modules, dist, log, .idea và file sao lưu nguồn. Không gửi secrets hoặc dữ liệu bệnh nhân thật.

## Nếu ổ đĩa ngoài làm bước clean bị treo

Có thể chuyển thư mục build sang ổ tạm mà vẫn chạy đúng mã nguồn trong Base-BE:

```bash
bash mvnw -Dckd.build.directory=/tmp/renal-insight-build clean verify
bash mvnw -Dckd.build.directory=/tmp/renal-insight-build spring-boot:run -Dspring-boot.run.profiles=local
```

Tùy chọn này chỉ đổi nơi lưu file build; không đổi database hoặc vị trí mã nguồn.

## Chính sách đăng nhập

Tài khoản đăng ký mới phải dùng mật khẩu 8–72 ký tự, gồm ít nhất một chữ hoa ASCII và một chữ số; vẫn giới hạn 72 byte UTF-8 theo bcrypt. Chính sách này không tự đổi mật khẩu đã tồn tại.

Sai mật khẩu 5 lần liên tiếp khóa đăng nhập trong 15 phút (HTTP 423). Trước lần thứ 5, trả 401. Lần sai thứ 5 được lưu vào DB dù request trả lỗi. Trong thời gian khóa, nhập đúng mật khẩu cũng chưa được đăng nhập; hết khóa thì được thử lại. Đăng nhập đúng đặt lại bộ đếm. Khóa tạm độc lập với trạng thái khóa/mở do admin. Migration V4 bổ sung cột, không sửa migration cũ.

## Lọc, thống kê và xuất kết quả

`GET /api/predictions`, `/api/predictions/summary`, `/api/predictions/export` và `/api/predictions/statistics` (bác sĩ) dùng chung `patientId`, `patientCode` (khớp chính xác), `from`, `to`, `outcome`, `status`. Thời gian ISO-8601 có múi giờ; `from` bao gồm, `to` loại trừ. Ví dụ `from=2026-12-01T00:00:00Z&to=2027-01-01T00:00:00Z`. Bộ lọc được áp dụng cùng điều kiện quyền truy cập, kể cả khi xuất CSV. CSV lịch sử tối đa 10.000 kết quả mỗi lần; thu hẹp bộ lọc nếu vượt giới hạn.

Trang Statistics dành cho bác sĩ/admin, mặc định chọn 30 ngày gần nhất, hiển thị tổng số, số thành công, tỷ lệ nhãn nguy cơ trên kết quả thành công và biểu đồ phân bố nhãn/số lượt theo ngày UTC. Admin có cùng bộ lọc tại `/api/admin/stats`; tài khoản thường chỉ xem dữ liệu được phép. Tỷ lệ nhãn tổng hợp không phải xác suất bệnh của một cá nhân. Trang chi tiết có Print / Save PDF, gồm mã hồ sơ, nhãn, 13 chỉ số, thời gian và tuyên bố hỗ trợ sàng lọc.

## Health Check quản trị

`GET /api/health` giữ vai trò liveness công khai. `GET /api/admin/health` yêu cầu JWT admin, kiểm tra `SELECT 1` và AI `/health`, timeout mặc định 3 giây (`HEALTH_TIMEOUT_MS`). Kết quả chung: UP khi cả DB/AI UP, DEGRADED khi DB UP nhưng AI DOWN, DOWN khi DB DOWN. Trang System health hiển thị thời điểm kiểm tra, thời gian phản hồi và tự cập nhật mỗi 30 giây. Phiên bản mô hình chỉ hiển thị nếu AI trả về.

Riêng endpoint kiểm tra quản trị, JWT còn hạn của admin duy nhất trong cấu hình được kiểm tra chữ ký/email/vai trò mà không truy vấn DB, để vẫn đọc được trạng thái khi DB hỏng. Các endpoint nghiệp vụ tiếp tục kiểm tra trạng thái tài khoản từ DB ở mỗi request.

## Chạy toàn hệ thống bằng Docker Compose

1. Sao chép `.env.example` thành `.env`, đặt `MYSQL_ROOT_PASSWORD`, `JWT_SECRET` (ít nhất 32 ký tự), `ADMIN_EMAIL`, `ADMIN_PASSWORD` và tùy chọn `AI_API_KEY`.
2. Chạy `docker compose up --build -d` tại thư mục gốc.
3. Mở frontend ở `http://localhost:5173`; backend/Swagger ở `http://localhost:8080/swagger-ui/index.html`. Frontend container chuyển `/api` đến backend; backend gọi AI qua tên dịch vụ `ai` và MySQL qua `mysql`.
4. Xem trạng thái bằng `docker compose ps`, log bằng `docker compose logs backend ai`. Dừng bằng `docker compose down`; dữ liệu MySQL nằm trong volume và được giữ lại.

Compose có bốn dịch vụ: mysql, ai, backend, frontend. AI có thể khởi động ở trạng thái mô hình chưa nạp; backend vẫn chạy để quản trị kiểm tra sự cố. Docker cần truy cập mạng khi build image lần đầu.

## Tái lập mô hình bàn giao

Mô hình mặc định là `ai-service/app/models/best_model.pkl`: Pipeline gồm SimpleImputer (median), SMOTE và RandomForestClassifier theo notebook. Giữ tệp mô hình cũ để đối chiếu; API vẫn chỉ trả nhãn, yêu cầu đủ 13 chỉ số.

Từ `ai-service`, dùng Python 3.12:

```bash
python -m pip install -r requirements-training.txt -r requirements-dev.txt
python training/train_model.py --trials 30 --jobs 2
python -m pytest
```

Script chia train/test theo seed 42, stratify 80/20, tối ưu F1-macro bằng CV 5 fold chỉ trên train và đánh giá test riêng. Tệp `best_model.metrics.json` được sinh từ kết quả thực, kèm phiên bản thư viện, chỉ mục test và SHA-256 của dữ liệu/mô hình. Test artifact nạp chính Pipeline và đối chiếu lại ma trận nhầm lẫn/F1/ROC-AUC. Kết quả này chỉ là đánh giá trên bộ dữ liệu nghiên cứu đã bàn giao.

## Nhãn kết quả và Accuracy của batch

Giao diện dùng CKD cho lớp 1 và No CKD cho lớp 0. CSV/XLSX batch nhận thêm cột Class tùy chọn (0, 1, No CKD hoặc CKD). Nhãn này chỉ phục vụ đối chiếu, được loại khỏi payload gửi AI và không đổi dự đoán của mô hình. File không có Class vẫn dùng bình thường.

Cột Accuracy hiển thị 100% nếu dự đoán khớp nhãn đã cung cấp, 0% nếu không khớp, N/A nếu thiếu nhãn hoặc không có kết quả hợp lệ. Accuracy tổng hợp = số dự đoán đúng / số dự đoán thành công có nhãn; các dòng lỗi hoặc không có nhãn không nằm trong mẫu số. Chỉ số này không phải prediction confidence. Xuất CSV batch có cả classification, expectedClassification và accuracyPercent.

Dự đoán đơn cũng có ô Reference label tùy chọn và mục Accuracy trên thẻ kết quả. Nhãn đối chiếu chỉ dùng trong giao diện, không được gửi vào AI; không có nhãn thật thì hiển thị N/A. Nhãn đối chiếu được giữ khi xem chi tiết trong cùng phiên giao diện, không lưu vào DB và bị xóa khi đăng xuất/tải lại trang.
