# Ứng dụng di động tra cứu thông tin lễ hội và sự kiện văn hóa - du lịch Việt Nam trên nền tảng Android.

## Các chức năng

**Chế độ khách:**
-	Hiển thị thông tin chi tiết sự kiện: Cung cấp đầy đủ dữ liệu gồm tên lễ hội, địa điểm tổ chức, thời gian (ngày bắt đầu – ngày kết thúc) và danh sách các hoạt động nổi bật (lễ khai mạc, bế mạc, hội chợ, triển lãm, đêm nhạc...)
-	Tìm kiếm thông minh: Cho phép tra cứu nhanh theo từ khóa tên lễ hội hoặc theo tên tỉnh/thành phố.
-	Bộ lọc đa điều kiện: Lọc danh sách sự kiện theo địa phương, danh mục và theo khoảng thời gian tùy chọn (có kiểm tra ràng buộc logic: ngày bắt đầu phải nhỏ hơn hoặc bằng ngày kết thúc)
-	Phân loại danh mục (Categories): Chia các sự kiện thành các thẻ (Tab) rõ ràng trên màn hình chính để người dùng dễ lướt: Lễ hội truyền thống, Âm nhạc & Giải trí, Triển lãm nghệ thuật, Lễ hội ẩm thực...
-	Đọc tin tức & Sự kiện liên quan: Tin tức đã duyệt hiển thị dưới dạng thẻ link ở trang chủ và trong kết quả tìm kiếm; bài báo gắn với lễ hội hiển thị ngay trong trang chi tiết lễ hội (mở trang báo gốc trong ứng dụng). Trang chủ cũng gợi ý các lễ hội liên quan cùng chủ đề hoặc địa phương.
-	Tích hợp bản đồ & Chỉ đường: Gắn tọa độ địa điểm tổ chức vào từng lễ hội. Trang chi tiết hiển thị thẻ vị trí; chạm thẻ hoặc bấm "Chỉ đường" sẽ mở địa điểm trên Google Maps.
-	Chia sẻ sự kiện: Nút chia sẻ nhanh thông tin lễ hội qua Zalo, Facebook, Messenger cho bạn bè cùng đi

**Chế độ người dùng:**
-	Đăng ký & Đăng nhập tài khoản: Cho phép người dùng tạo tài khoản và đăng nhập để sử dụng các tính năng cá nhân hóa.
-	Lưu sự kiện yêu thích & Nhắc lịch (Bookmark & Notification): Cho phép người dùng "Thả tim" lưu lại lễ hội quan tâm (lưu bằng SQLite/Room Database) và tự động gửi thông báo nhắc nhở trước khi lễ hội diễn ra 1-2 ngày hoặc khi có cập nhật mới nhất
-	Mời bạn bè tham gia sự kiện: Cho phép gửi lời mời trực tiếp cho bạn bè trong ứng dụng cùng tham gia lễ hội và tự động đồng bộ thông báo nhắc lịch, cập nhật mới nhất tương tự tính năng yêu thích
-	Quản lý hồ sơ cá nhân (đổi tên, ảnh đại diện, đổi mật khẩu)

**Chế độ quản trị:**
-	Quản lý dữ liệu lễ hội: Cho phép tài khoản Admin thêm/sửa/xóa lễ hội trực tiếp trên app (dùng Firebase), thay vì phải nhập dữ liệu cứng (hardcode)
-	Kiểm duyệt tin tức tự động (RSS News Moderation): Thu thập bài viết từ các nguồn cấp dữ liệu báo chí (RSS), cho phép Admin lọc, gắn thẻ lễ hội liên quan và phê duyệt nội dung trước khi hiển thị cho người dùng


``Sơ đồ kiến trúc tổng thể``

[![Sơ đồ kiến trúc tổng thể](https://gitdiagram.com/diagram-badge.svg)](https://gitdiagram.com/notoxus/fesnews?utm_source=readme&utm_medium=badge)

``UML - Use Case Diagram``
![UML - Use Case Diagram](usecase.webp)

``UML - Class Diagram``
![UML - Class Diagram](fesnews.webp)


