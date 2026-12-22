auto_github_sync: true # Dự án đã kết nối GitHub (trungdzid3/HyperIsland). Tự động kiểm tra bảo mật, commit và push sau mỗi task hoàn tất.

# Quy tắc cục bộ - HyperIsland
- Ngôn ngữ giao diện ưu tiên: Tiếng Việt (`app/src/main/res/values-vi/strings.xml`).
- `origin` trỏ tới `https://github.com/trungdzid3/HyperIsland.git` (repo private riêng).
- `upstream` trỏ tới `https://github.com/D4vidDf/HyperBridge.git` (repo gốc).
- Giữ nguyên Secret Guard: không commit `local.properties`, `*.jks`, `*.keystore`, `*.pem`, `*.key`, `.env*`, `build/`, `test_results.json`, `__pycache__/`.
