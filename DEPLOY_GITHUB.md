# Hướng dẫn deploy project lên GitHub

## 1) Điều cần biết trước
- GitHub chỉ lưu source code.
- GitHub Pages chỉ chạy được frontend tĩnh.
- Spring Boot backend **không chạy trực tiếp trên GitHub Pages**.
- Vì vậy bạn cần:
  - Đẩy **frontend + backend** lên GitHub để lưu mã nguồn.
  - Deploy **frontend** lên GitHub Pages.
  - Deploy **backend Spring Boot** lên Render, Railway hoặc VPS.

## 2) Phần đã được sửa trong project này
- Frontend không còn gọi cứng `http://localhost:8080`.
- Frontend dùng biến môi trường `VITE_API_BASE_URL`.
- Frontend đã đổi sang `HashRouter` để tránh lỗi 404 khi refresh trên GitHub Pages.
- Vite đã có cấu hình `base` phù hợp khi build trên GitHub Actions.
- Backend CORS không còn khóa cứng `http://localhost:5173` mà dùng biến `CORS_ALLOWED_ORIGINS`.
- Đã thêm workflow deploy GitHub Pages tại `.github/workflows/deploy-frontend-pages.yml`.
- Đã thêm file `.env.example` cho frontend và backend.

## 3) Đẩy source code lên GitHub
Tại thư mục gốc chứa `frontend` và `Blog_api`:

```bash
git init
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPO.git
git push -u origin main
```

## 4) Deploy backend
Bạn deploy thư mục `Blog_api` lên Render hoặc Railway.

### Biến môi trường backend cần cấu hình
Dựa trên `Blog_api/.env.example`, tạo các biến môi trường trên nơi deploy backend:
- `MONGO_DATABASE`
- `MONGO_USER`
- `MONGO_PASSWORD`
- `MONGO_CLUSTER`
- `CLOUD_NAME`
- `CLOUD_API_KEY`
- `CLOUD_API_SECRET`
- `CORS_ALLOWED_ORIGINS`

Ví dụ `CORS_ALLOWED_ORIGINS`:
```text
http://localhost:5173,https://YOUR_USERNAME.github.io
```

Sau khi deploy xong backend, bạn sẽ có URL dạng:
```text
https://your-backend-name.onrender.com
```

## 5) Deploy frontend lên GitHub Pages
Repository này đã có workflow sẵn.

### Bật GitHub Pages
- Vào repo trên GitHub
- Chọn **Settings**
- Chọn **Pages**
- Ở mục **Build and deployment**
- Chọn **Source = GitHub Actions**

### Tạo repository variable cho frontend
- Vào **Settings**
- Chọn **Secrets and variables**
- Chọn **Actions**
- Chọn tab **Variables**
- Tạo biến mới:
  - Name: `VITE_API_BASE_URL`
  - Value: URL backend đã deploy, ví dụ `https://your-backend-name.onrender.com`

Sau đó push lại code hoặc chạy workflow thủ công ở tab **Actions**.

## 6) Chạy local sau khi đã sửa

### Frontend local
Tạo file `frontend/.env.local`:
```env
VITE_API_BASE_URL=http://localhost:8080
```

Chạy:
```bash
cd frontend
npm install
npm run dev
```

### Backend local
Tạo file `Blog_api/.env` theo mẫu trong `Blog_api/.env.example`, rồi chạy:
```bash
cd Blog_api
./mvnw spring-boot:run
```

Windows PowerShell:
```powershell
cd Blog_api
.\mvnw.cmd spring-boot:run
```

## 7) Lưu ý rất quan trọng
- Không đẩy file `.env` thật lên GitHub.
- Nếu trước đây bạn đã lỡ để secret MongoDB hoặc Cloudinary trong project, hãy **đổi ngay** mật khẩu / API key / secret.
- GitHub Pages chỉ là frontend. Nếu backend chưa deploy thì frontend online vẫn không lấy được dữ liệu.
