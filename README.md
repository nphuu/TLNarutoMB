# Naruto Mobile Dịch (Android C++ NDK + ML Kit + Gemini)

Công cụ dịch vùng hộp thoại cố định theo thời gian thực dành riêng cho **Naruto Mobile (火影忍者手游 - Tencent)**.

## Đặc điểm kỹ thuật
- **Nhân C++17 (`NDK` + `CMake` `-O3`)**: Đọc trực tiếp `DirectByteBuffer` từ phần cứng, so khớp chữ thay đổi theo lưới sáng/cạnh `< 0.1ms`, chờ hiệu ứng chữ chạy (typewriter) dừng mới dịch, cắt riêng vùng hộp thoại (không copy toàn màn hình), lưu bộ nhớ đệm `LRU` 160 câu và nạp từ điển thuật ngữ Naruto Mobile.
- **Nhẹ RAM (~25 - 35 MB)**: Chỉ dùng 1 thư viện nhận diện chữ Trung trên máy (`com.google.mlkit:text-recognition-chinese`), không gánh framework UI nặng.
- **Chạm xuyên 100% khi chơi game**: Khung quét và khung phụ đề cho phép chạm xuyên qua để bấm hội thoại hoặc tung chiêu bình thường; phụ đề đặt tách khỏi vùng quét nên không bao giờ tự dịch đè vòng lặp.

## Cách lấy file APK tải về điện thoại

### Cách 1: Tải trực tiếp từ GitHub (Không cần cài SDK vào máy)
1. Tạo 1 repository mới trên GitHub (đặt chế độ **Public** để tải thẳng trên điện thoại không cần đăng nhập).
2. Chạy lệnh đẩy code lên GitHub trong thư mục này:
   ```powershell
   git init
   git add .
   git commit -m "Init Naruto Mobile Translator"
   git branch -M main
   git remote add origin https://github.com/nphuu/TLNarutoMB.git
   git push -u origin main
   ```
3. Đợi ~2-3 phút tại tab **Actions** trên GitHub cho tiến trình **Build Naruto Translator APK** chạy xong.
4. Trên điện thoại Android, mở thẳng đường dẫn sau để tải và cài đặt:
   `https://github.com/nphuu/TLNarutoMB/releases/download/latest/Naruto-Mobile-Dich.apk`

### Cách 2: Nếu để Repo Private (Bắn APK từ PC sang điện thoại qua Wi-Fi)
1. Tải gói `Naruto-Mobile-Dich-APK` trong tab **Actions** trên GitHub về máy tính và giải nén ra `Naruto-Mobile-Dich.apk`.
2. Mở terminal chạy:
   ```powershell
   python serve_apk.py Naruto-Mobile-Dich.apk
   ```
3. Mở Chrome trên điện thoại (cùng mạng Wi-Fi) nhập đường link `http://192.168.x.x:8080/Naruto-Mobile-Dich.apk` hiện trên màn hình để tải về máy.
