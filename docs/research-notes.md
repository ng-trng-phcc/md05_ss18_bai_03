# Tài liệu và phiên bản

Kế thừa SS18 bài 02 commit `d94712297cffb3a08cb63447510378340a1f553f`: Java 21.0.13.1, Spring Boot 3.5.16, SLF4J 2.0.18, Logback 1.5.34, LogstashEncoder 8.1, console MDC và JSON rolling.

- [Appender Logback](https://logback.qos.ch/manual/appenders.html), [cấu hình](https://logback.qos.ch/manual/configuration.html), [kiến trúc](https://logback.qos.ch/manual/architecture.html): `AppenderBase<ILoggingEvent>` có lifecycle; sự kiện cần chuẩn bị và chụp dữ liệu trước khi chuyển thread.
- [SLF4J](https://www.slf4j.org/manual.html): MDC là context của thread; dùng bản sao trên `ILoggingEvent`, không đọc MDC từ worker.
- [Java 21 HttpClient](https://docs.oracle.com/en/java/javase/21/docs/api/java.net.http/java/net/http/HttpClient.html): connect/request timeout và chính sách redirect; appender tắt redirect.
- [Discord webhook](https://docs.discord.com/developers/resources/webhook): execute thường trả 204; `wait=true` trả 200 và message. Với `wait=false`, HTTP thành công không thay cho xác nhận trực quan trong channel.
- [Discord message](https://docs.discord.com/developers/resources/message): description tối đa 4096 ký tự; field value tối đa 1024 và tổng nội dung embed 6000. Appender giới hạn description 1000 code point, logger 256, request ID 128; JSON qua Jackson, không ghép chuỗi.
- [Discord rate limits](https://docs.discord.com/developers/topics/rate-limits): 429 có `Retry-After`/`retry_after` để định thời khi retry. Bài này không retry tự động, ghi nhận thất bại và tránh retry storm.
- [Spring Boot 3.5 logging](https://docs.spring.io/spring-boot/3.5/reference/features/logging.html): logback-spring.xml khởi tạo trước Spring context, do đó appender không dựa vào Spring DI.
