# Import lễ hội lên Firestore

Script đọc `festivals_vietnam.json` và ghi vào collection `festivals` của Firestore.

## Chuẩn bị key (làm 1 lần)

1. Vào Firebase Console → chọn project `vi-fesnews`.
2. **Project settings** → tab **Service accounts**.
3. Bấm **Generate new private key** → tải file JSON về.
4. Đổi tên file thành `serviceAccountKey.json` và đặt vào thư mục `tools/`.

File này đã được thêm vào `.gitignore`, không bị commit.

## Chạy thử (không ghi gì)

```bash
node tools/import_festivals.mjs --dry-run
```

Script sẽ in ra danh sách lễ hội sẽ tạo mới / cập nhật.

## Ghi thật lên Firestore

```bash
node tools/import_festivals.mjs --apply
```

## Cách script xử lý dữ liệu

- Khớp `id` trước; nếu không thấy thì khớp theo tên (bỏ dấu, không phân biệt hoa thường).
- Khớp được thì **cập nhật đúng document cũ**, không tạo bản trùng.
- Chỉ ghi các trường có trong JSON; các trường khác trên Firestore được giữ nguyên.
- Tự thêm `updatedAt`.
- Nếu `id` trong JSON không tồn tại và tên cũng không khớp, script tạo document mới với id đó.
- Ghi theo batch, tối đa 400 document/lần.

## Tùy chọn

```bash
node tools/import_festivals.mjs --file /duong/dan/file.json --apply
node tools/import_festivals.mjs --key /duong/dan/key.json --apply
node tools/import_festivals.mjs --project vi-fesnews --apply
```

Có thể dùng biến môi trường `GOOGLE_APPLICATION_CREDENTIALS` thay cho `--key`.

# Import lịch trình (activities) cho lễ hội

Script đọc `tools/festival_activities.json` và **chỉ cập nhật** trường `activities`
+ `updatedAt` của các lễ hội đã có trên Firestore. Không tạo lễ hội mới và không
đụng các trường khác.

```bash
node tools/import_activities.mjs                 # xem trước
node tools/import_activities.mjs --apply         # ghi thật
```

Mỗi hoạt động trong JSON:

```json
{
  "name": "Lễ khai mạc",
  "date": "2026-12-15",
  "start": "08:00",
  "end": "10:00",
  "venue": "Quảng trường Lâm Viên",
  "description": "..."
}
```

- `date` bắt buộc, dạng `yyyy-MM-dd`, theo giờ Việt Nam.
- `start`/`end` bắt buộc, trừ khi đặt `"allDay": true`.
- Lễ hội được khớp theo `id`, nếu không thấy thì khớp theo tên (bỏ dấu).
- Script cảnh báo nếu hoạt động nằm ngoài khoảng ngày của lễ hội.
- `id` của hoạt động được tạo cố định theo document + thứ tự, chạy lại không bị trùng.
