# Kiến trúc custom appender

Ví dụ cũ chỉ nhận biết ERROR, không tạo JSON, cấu hình webhook, POST hay xử lý lỗi. `DiscordAppender` thực sự extends `AppenderBase<ILoggingEvent>` và có kiểm tra `Level.ERROR` cùng `ThresholdFilter` ở Logback. Console `%X{requestId}` và FILE JSON rolling giữ nguyên; `requestId` được lấy từ event, chuẩn bị deferred processing rồi sao chép vào record bất biến trước khi xếp hàng.

Một worker, hàng đợi tối đa 64, từ chối không chặn khi đầy và phát cảnh báo qua status Logback, không dùng SLF4J trong appender. HttpClient timeout kết nối 3 giây / request 5 giây mặc định, không theo redirect. `stop()` ngừng nhận event, đợi tối đa 6 giây rồi hủy công việc đang chờ. Không có hàng đợi bền vững, retry tự động, exactly-once hoặc bảo đảm giao nhận; event có thể mất khi queue đầy, lỗi hoặc dừng.

`DISCORD_WEBHOOK_URL` được Java đọc trực tiếp từ môi trường, không đi qua thay thế biến XML của Logback: status listener có thể in giá trị thay thế. Thử nghiệm sentinel giả xác nhận URL không được in trong console. Thông báo tắt mặc định; test HTTP chỉ cho phép loopback literal khi `DISCORD_WEBHOOK_TEST_MODE=true`; chế độ thật chỉ chấp nhận HTTPS host Discord. Không nhận destination từ HTTP request.
