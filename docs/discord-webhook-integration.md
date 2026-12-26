# Tích hợp Discord

Payload mock thực tế ở `evidence/mock-webhook-received-payload.json`: embed đỏ `16711680`, description `Lỗi DB`, level ERROR, logger thực, timestamp event và `allowed_mentions.parse=[]`. Request header và payload cùng requestId `e9fbf7a8-1f52-4e9f-a70a-297f0cd2ef94`; exception dùng `086279f3-6c5f-4dbd-91da-39dfdd2d2f55`. Độ trễ một lần mock đo từ event đến receiver là 69.5 ms; con số này không đại diện cho Discord thật. Stack trace đầy đủ vẫn ở log cục bộ, không gửi toàn bộ ra ngoài.

Demo thật cần webhook dành riêng do người dùng cung cấp qua terminal riêng: `scripts/run-discord-demo.sh` đọc ẩn, không nhận URL qua tham số, không bật shell tracing, chỉ sinh một ERROR, giới hạn logger, tắt startup probe, sau đó dừng JVM và xóa file tạm. Xóa biến ở shell không xóa bản sao trong tiến trình con đang chạy, vì vậy script cũng dừng tiến trình. Không chụp màn hình khi nhập secret.

**Discord thật:** người dùng chạy script với webhook thử được phép; HTTP 204 và ảnh channel do người dùng cung cấp xác nhận embed đỏ có `Lỗi DB`, logger và request ID `24ffc55b-a053-4796-a3aa-1e4551f54613`. Ảnh người dùng cung cấp chỉ chứa notification, không có sidebar hoặc thông tin tài khoản. HTTP 204 từ mock là một thử nghiệm riêng.

ERROR cho mỗi sự kiện có thể gây alert fatigue. Trong production cần xem xét fingerprint, dedup, grouping, cooldown, circuit breaker, theo dõi delivery và hàng đợi bền; đây là cơ chế ở tầng ứng dụng, khác cảnh báo metric của Prometheus/Alertmanager. Không đưa dữ liệu khách hàng, token, mật khẩu hay transaction thật vào message.
