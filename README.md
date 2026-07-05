# 🍎 Hứng Trái Cây — Game Android TV cho bé

Game đơn giản, vui nhộn cho bé 7 tuổi chơi trên tivi Android (Xiaomi TV, Google TV…),
điều khiển **hoàn toàn bằng remote tivi**.

## 🎮 Cách chơi

- Nhấn **OK** để bắt đầu.
- Dùng nút **◀ ▶** trên điều khiển để di chuyển giỏ 🧺.
- Hứng trái cây rơi xuống: mỗi trái được **1 ⭐**.
- Để rơi mất trái cây sẽ mất 1 ❤️ — hết 3 tim là hết lượt.
- Càng chơi lâu trái cây rơi càng nhanh. Có lưu **kỷ lục** 🏆.
- Nút **Back** khi đang chơi sẽ quay về màn hình bắt đầu.

## 📥 Tải APK

Mỗi lần code được đẩy lên, GitHub Actions sẽ tự build APK:

1. Vào tab **Releases** của repo này (hoặc tab **Actions** → chọn lần chạy mới nhất).
2. Tải file **`HungTraiCay.apk`**.

## 📺 Cách cài lên tivi Xiaomi

**Cách 1 — Qua USB:**
1. Chép `HungTraiCay.apk` vào USB, cắm vào tivi.
2. Trên tivi, bật *Cài đặt → Bảo mật → Cho phép cài ứng dụng không rõ nguồn gốc* (Unknown sources).
3. Mở ứng dụng quản lý file trên tivi (File Manager / Mi Explorer), mở USB, bấm vào file APK để cài.

**Cách 2 — Gửi từ điện thoại:**
1. Cài app **Send files to TV** trên cả điện thoại và tivi (có trên Google Play).
2. Tải APK về điện thoại rồi gửi sang tivi, sau đó mở file trên tivi để cài.

Sau khi cài, game **Hứng Trái Cây** sẽ xuất hiện trong danh sách ứng dụng của tivi.

## 🔧 Build từ mã nguồn

```bash
./gradlew assembleRelease
# APK nằm ở: app/build/outputs/apk/release/app-release.apk
```

Yêu cầu: JDK 17+, Android SDK (compileSdk 34).
