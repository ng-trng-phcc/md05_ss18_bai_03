# Cô lập lỗi

Các kiểm tra qua ứng dụng và mock loopback: tắt cấu hình vẫn ghi ERROR console/JSON và không gửi; TRACE, DEBUG, INFO, WARN thực sự xuất hiện trong console nhưng số POST là 0; một ERROR tạo đúng một POST HTTP 204. HTTP 400, 500, 429 và lỗi kết nối không ngăn ứng dụng trả lời. HTTP 500 và 429 mỗi trường hợp chỉ quan sát một request, không có vòng lặp đệ quy. 429 được ghi thất bại, không retry.

Mock trì hoãn 1500 ms với timeout 200 ms; request ứng dụng trả sau 7.5 ms, worker báo timeout. Test queue dung lượng 1 thực sự tạo overflow và xác nhận cảnh báo cùng shutdown có giới hạn. Các log nhạy cảm không được ghi qua SLF4J bởi appender; không ghi response body/exception chứa URL. Một sentinel giả được đưa trong URL mock và không xuất hiện trong console logs.

Real delivery riêng trả HTTP 204 và notification đã được xác nhận bằng ảnh người dùng cung cấp. Kết quả local không bảo đảm mọi thông báo sẽ đến.
