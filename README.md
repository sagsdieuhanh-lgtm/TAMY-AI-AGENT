# TAMY AI AGENT 2.0 RC1

**Ứng viên kiểm thử — không phải bản phát hành hoàn chỉnh.** Android 8+, target 35, tiếng Việt.

## Bắt đầu

- Cài APK đã ký (chỉ dùng bản có nguồn tin cậy). Tamy mở giao diện tối với quả cầu, trạng thái, lịch sử hội thoại trong phiên và ô nhắn cố định.
- Chọn Ghép XiaoZhi. Ứng dụng yêu cầu OTA bằng mã thiết bị ngẫu nhiên; nhập mã ghép trên trang XiaoZhi nếu được trả về. Nếu máy chủ không hỗ trợ Android, cấu hình WSS/ID/token được cấp trong Cài đặt > Nâng cao. Không kèm tài khoản, máy chủ riêng, khóa hoặc thông tin nghiệp vụ.
- Chạm quả cầu để bắt đầu ghi âm, chạm lần nữa để gửi, dùng Dừng để hủy. Đường thoại sử dụng AudioRecord -> Opus MediaCodec -> WebSocket v1, nhận gói Opus -> MediaCodec -> AudioTrack. Phiên này giới hạn 45 giây ghi; mỗi lượt tạo kết nối mới. Tính tương thích codec và máy chủ chưa được thử trên điện thoại. Dừng không phải tính năng tự nhận ngắt lời/AEC.
- Hey Tamy là nhận dạng giọng Android ở foreground, không dùng Picovoice, chưa đánh thức khi màn hình khóa. Có thể dùng mạng của dịch vụ nhận dạng Android. Khi chưa ghép, micro dùng nhận dạng Android và các lệnh cơ bản trên máy.
- Tool calling qua MCP của XiaoZhi: xem giờ Việt Nam; đếm UPDATE CXR/READ & SIGN chưa xử lý trên máy (opt-in, không gửi nội dung thư). Chưa thử với server AI thật. Không gửi thư, không ký READ & SIGN, không cho AI tùy ý chạy lệnh hoặc truy cập hồ sơ.
- Chat text dùng XiaoZhi detect hoặc API chat completions tự cấu hình. Tùy chọn chat completions có lịch sử trong phiên; chưa bảo đảm nhớ ngữ cảnh giữa các phiên XiaoZhi.
- Việc: cho phép đọc thông báo Android (toàn máy, mã chỉ xử lý Gmail); lọc UPDATE CXR và READ & SIGN, trích hạn, nhắc việc, kiểm tra nền khoảng 15 phút khi Android cho phép, bản tin 07h/19h. Đây không phải toàn bộ Gmail. API Gmail chỉ đọc với access token do chủ tài khoản cấp, chưa có Google Sign-In/refresh token. Không tự ký. Chỉ bật Telegram nếu được phép chia sẻ nội dung thư; bot token và chat ID tự cấu hình. Không xác minh đã gửi bằng tài khoản thực.
- Lịch VJ: nhập 2 XLSX cùng cấu trúc FPL được hỗ trợ, so sánh đăng bạ và giờ, chuyến thiếu đánh dấu cần xác nhận, sửa bản nháp rồi mở ứng dụng email. Không tự gửi. Kiểm tra lịch bay chính thức và qua đêm trước khi sử dụng.
- Giải trí: mở YouTube tìm nhạc, karaoke, radio/podcast; tùy chọn API để mở kết quả đầu tiên. Không phát nhạc nền tích hợp. Trợ lý còn có lịch Android, nhắc/báo thức qua app đồng hồ, ghi chú, đọc tài liệu TXT/PDF có chữ (PDF Android 15+), thời tiết tham khảo và tin tức.
- Samsung DeX: activity cho phép đổi kích thước, nhập bằng bàn phím. Chưa thử trên DeX thật.
- Dữ liệu riêng trong SharedPreferences, không sao lưu Android; token chưa mã hóa riêng qua Keystore. Không commit token, khóa ký, file lịch thật, nội dung email. Chưa bật micro nền. Mọi tính năng mạng cần kết nối và quyền phù hợp.

## Kiểm thử

Đã build cục bộ với Android Platform 35 / Build Tools 35, kiểm tra chữ ký APK v2/v3. Chạy kiểm thử JVM cho so sánh FPL, phân loại email, trích hạn, ID thiết bị, tóm tắt và khung WebSocket (text/binary, fragmented, ping/pong, masking, malformed frame). Không có thiết bị hoặc emulator Android, không có session xác thực XiaoZhi/Gmail/Telegram, nên chưa chứng minh tương thích codec, ghép thiết bị, audio, wake, thông báo, hiệu năng hay DeX trong thực tế.

## Build

Dự án Gradle Android thông thường: JDK 17+, SDK 35, AGP 8.7.3. Chạy `gradle :app:assembleDebug` (nếu có Gradle phù hợp). APK debug dùng khóa debug tại máy build. Không commit khóa ký.

Sau đó kiểm tra lần lượt trên máy thật: cài mới/cập nhật APK, micro bị từ chối, ghép XiaoZhi, hỏi/đáp âm thanh, tool gọi giờ, ngắt mạng, hủy phiên, đọc thông báo Gmail mẫu/ thật, R&S không tự ký, Telegram chỉ khi opt-in, bản tin nền, xoay màn hình và DeX. Chỉ phát hành production khi các mục bắt buộc đạt.
