# PROJECT_CONTEXT — HyperIsland

## 1. Mục đích dự án
**Đảo Hyper** — bản fork Việt hóa và nền tảng tùy biến riêng từ **HyperBridge** (`D4vidDf/HyperBridge`, Apache-2.0) cho HyperOS. Chuyển tiếp thông báo Android thông thường sang cơ chế Focus Notification / HyperIsland (Super Island) gốc của HyperOS mà không cần root (hỗ trợ tùy chọn Shizuku/Sui).

## 2. Cấu hình Git & Remote
- `origin`: `https://github.com/trungdzid3/HyperIsland.git` (public, `auto_github_sync: true`)
- `upstream`: `https://github.com/D4vidDf/HyperBridge.git` (branch gốc: `master`)
- Nhánh chính: `master`

## 3. Kiến trúc & Thông số Build
- Ngôn ngữ / UI: Kotlin, Jetpack Compose, Material 3, Navigation 3, Room, DataStore, Shizuku API
- Module chính: `app/` (`applicationId = "com.d4viddf.hyperbridge"`)
- SDK trong `app/build.gradle.kts`: `compileSdk = 37`, `minSdk = 35`, `targetSdk = 37`, `versionName = "0.6.0"`
- Gradle wrapper: `9.6.0` (JDK 21 tại `C:\Program Files\Java\jdk-21.0.12.1`)

## 4. Bản đồ code chính
| Đường dẫn | Vai trò |
| :--- | :--- |
| `app/src/main/res/values/strings.xml` | Tài nguyên chuỗi gốc tiếng Anh (1.901 mục: 1.888 translatable, 13 `translatable="false"`) |
| `app/src/main/res/values-vi/strings.xml` | Bản Việt hóa đầy đủ (1.888/1.888 mục translatable: `<string>`, `<string-array>`, `<plurals>`) |
| `app/src/main/java/com/d4viddf/hyperbridge/ui/screens/settings/InfoScreen.kt` | Bộ chọn ngôn ngữ trong app (`AppCompatDelegate.setApplicationLocales`, dòng 400–480; đã thêm `"Tiếng Việt" to "vi"`) |
| `app/src/main/java/com/d4viddf/hyperbridge/util/DocumentationUrls.kt` | Điều hướng URL tài liệu / changelog theo locale (dòng 1–76) |
| `app/src/main/java/com/d4viddf/hyperbridge/data/` | Lưu trữ Room, DataStore, repository |
| `app/src/main/java/com/d4viddf/hyperbridge/service/` | `NotificationReaderService`, `PermanentIslandManager`, `IslandTransitionCoordinator`, `WidgetOverlayService`, `widget/WidgetFrameDiffTracker`, `InlineReplyService` |
| `app/src/main/java/com/d4viddf/hyperbridge/ui/components/` | `EnginePreview.kt`, `island/HyperOsIslandPreview.kt` (spring motion `0.72f/380f`, `AnimatedContent` + haptic) |
| `app/src/main/java/com/d4viddf/hyperbridge/receiver/` | Các receiver sự kiện hệ thống, boot, action trên đảo, Shizuku/widget |
| `app/src/main/java/com/d4viddf/hyperbridge/integration/` | Tích hợp hệ thống và bên thứ ba |
| `app/src/main/java/com/d4viddf/hyperbridge/models/` | Data models & schema |
| `app/src/main/java/com/d4viddf/hyperbridge/ui/` | Các màn hình Compose (`home`, `settings`, `design`, `theme`, `translators`, `components`) |

## 5. Tiến độ tính năng
| Hạng mục | Trạng thái |
| :--- | :--- |
| Clone `D4vidDf/HyperBridge` & thiết lập `upstream` / `origin` | Hoàn tất |
| Tạo repo `trungdzid3/HyperIsland` (đã chuyển public) & đẩy commit gốc | Hoàn tất |
| Việt hóa `app/src/main/res/values-vi/strings.xml` (1.888/1.888 mục) | Hoàn tất |
| Thêm tùy chọn Tiếng Việt (`vi`) vào bộ chọn ngôn ngữ `InfoScreen.kt` | Hoàn tất |
| Đổi tên ứng dụng thành **Đảo Hyper** (`strings.xml`, `values-vi/strings.xml`, `AndroidManifest.xml`) | Hoàn tất |
| Điều phối chuyển trạng thái đảo `IslandTransitionCoordinator` + tích hợp `PermanentIslandManager` + unit test | Hoàn tất |
| Khử nhấp nháy khung widget `WidgetFrameDiffTracker` + tích hợp `WidgetOverlayService` + unit test | Hoàn tất |
| Nâng cấp spring physics (`0.72f/380f`), `AnimatedContent` morph và haptic cho `HyperOsIslandPreview` & `EnginePreview` | Hoàn tất |

## 6. Lưu ý kỹ thuật (Gotchas)
- `app/build.gradle.kts` khai báo `compileSdk = 37`. Android SDK Platform 37.0 (`android-37.0`) đã được cài đặt cục bộ tại `%LOCALAPPDATA%\Android\Sdk\platforms\android-37.0`; lệnh `:app:mergeDebugResources :app:testDebugUnitTest --no-daemon` chạy **BUILD SUCCESSFUL** với JDK 21.
- `C:\Program Files\Android\Android Studio\jbr` bị lỗi khi Gradle kiểm tra `JAVA_HOME`; hãy dùng `C:\Program Files\Java\jdk-21.0.12.1`.
- Còn 2 chuỗi giao diện nhỏ viết cứng trong code ngoài `strings.xml` (`ThemeCreatorScreen.kt:1254` `"Description"` và `TranslatorEditorScreen.kt:5309` `"Auto (From Notification or Preset)"`), có thể chuyển vào `strings.xml` khi bắt đầu tùy biến sâu.
- Có một số chuỗi mẫu trong `*Mockups.kt` và `EnginePreview.kt` chỉ dùng cho preview.
