# Kết quả xác minh

| Hạng mục | Thực tế | Kết quả |
|---|---|---|
| Maven | 13 test, 0 lỗi, 0 skip | PASS |
| Mức log thấp | TRACE/DEBUG/INFO/WARN có trong log; 0 POST | PASS |
| ERROR | một POST mock, HTTP 204, JSON hợp lệ, đỏ `16711680` | PASS |
| MDC | header và payload đều `e9fbf7a8-1f52-4e9f-a70a-297f0cd2ef94` | PASS |
| Exception | payload có request ID; stack trace chỉ giữ local | PASS |
| Lỗi HTTP / timeout / recursion | 400, 500, 429, kết nối lỗi, timeout được cô lập; không retry | PASS |
| Queue/lifecycle | overflow và shutdown được kiểm tra | PASS |
| URL secret giả | sentinel không xuất hiện trong console | PASS |
| Discord thật | HTTP 204; người dùng cung cấp ảnh embed đỏ | PASS |
| Ảnh channel công khai | ảnh người dùng cung cấp chỉ chứa notification | PASS |

11 ảnh local và ảnh tổng kết chụp bằng Kitty thật trên display biệt lập; ảnh HTTP 204 và ảnh channel không có sidebar do người dùng cung cấp. Không tuyên bố local mock là Discord thật.
