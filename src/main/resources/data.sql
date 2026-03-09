DROP DATABASE IF EXISTS bookstore;
CREATE DATABASE bookstore;

-- Insert Categories
INSERT INTO category (id, name) VALUES
(1, 'Tiểu thuyết'),
(2, 'Khoa học'),
(3, 'Lịch sử'),
(4, 'Kinh tế'),
(5, 'Công nghệ'),
(6, 'Tâm lý'),
(7, 'Văn học'),
(8, 'Thiếu nhi');

-- Insert Books (based on provided dataset)
INSERT INTO book (id, title, author, price, image_url, stock, category_id, active) VALUES
(2, 'Đắc Nhân Tâm', 'Dale Carnegie', 97000, 'https://covers.openlibrary.org/b/isbn/9780613918442-L.jpg', 73, 4, true),
(3, 'Tư Duy Nhanh Và Chậm', 'Daniel Kahneman', 120000, 'https://covers.openlibrary.org/b/isbn/9780374533557-L.jpg', 14, 6, true),
(4, 'Lược Sử Loài Ngưới', 'Yuval Noah Harari', 135000, 'https://covers.openlibrary.org/b/olid/OL27225385M-L.jpg', 57, 3, true),
(5, 'Clean Code', 'Robert C. Martin', 180000, 'https://covers.openlibrary.org/b/isbn/9780132350884-L.jpg', 9, 5, true),
(6, 'Harry Potter Và Hòn Đá Phù Thủy', 'J.K. Rowling', 110000, 'https://covers.openlibrary.org/b/olid/OL48544M-L.jpg', 41, 1, true),
(7, 'Những Ngườii Khốn Khổ', 'Victor Hugo', 145000, 'https://covers.openlibrary.org/b/olid/OL24953166M-L.jpg', 6, 7, true),
(8, 'Doraemon Truyện Dài', 'Fujiko F. Fujio', 45000, 'https://covers.openlibrary.org/b/isbn/9784092270114-L.jpg', 88, 8, true),
(9, 'Sapiens', 'Yuval Noah Harari', 140000, 'https://covers.openlibrary.org/b/olid/OL27225385M-L.jpg', 23, 3, true),
(10, 'Nhà Lãnh Đạo Không Chức Danh', 'Robin Sharma', 88000, 'https://covers.openlibrary.org/b/isbn/9781439109137-L.jpg', 35, 4, true),
(11, 'Python Crash Course', 'Eric Matthes', 195000, 'https://covers.openlibrary.org/b/isbn/9781593279288-L.jpg', 12, 5, true),
(12, 'Đọc Vị Bất Kỳ Ai', 'David J. Lieberman', 78000, 'https://covers.openlibrary.org/b/isbn/9781567319316-L.jpg', 64, 6, true),
(13, 'Chiến Tranh Và Hòa Bình', 'Leo Tolstoy', 165000, 'https://covers.openlibrary.org/b/isbn/9780241265543-L.jpg', 27, 7, true),
(14, 'Cậu Bé Mang Pyjama Sọc', 'John Boyne', 65000, 'https://covers.openlibrary.org/b/isbn/9780399559310-L.jpg', 19, 1, true),
(15, 'Bí Mật Tư Duy Triệu Phú', 'T. Harv Eker', 92000, 'https://covers.openlibrary.org/b/olid/OL32477062M-L.jpg', 52, 4, true),
(18, 'Yêu Trên Từng Ngón Tay', 'Thành Thiên', 99000, 'https://inthienhang.com/wp-content/uploads/2020/03/mau-bia-sach-dep.jpg.webp', 31, 7, true)
ON DUPLICATE KEY UPDATE
title = VALUES(title),
author = VALUES(author),
price = VALUES(price),
image_url = VALUES(image_url),
stock = VALUES(stock),
category_id = VALUES(category_id),
active = VALUES(active);

-- Insert Roles
INSERT INTO role (id, name, description) VALUES
(1, 'ADMIN', 'Quản trị viên'),
(2, 'USER', 'Người dùng');

-- Insert Admin User (password: admin123 - BCrypt encoded)
-- Password hash: $2a$10$N9qo8uLOickgx2ZMRZoMy.MqrqQzBZN0UfGNEsKYGsNQpomJ.Dzbe
INSERT INTO user (id, username, password, email, phone) VALUES
(1, 'admin', '$2a$10$N9qo8uLOickgx2ZMRZoMy.MqrqQzBZN0UfGNEsKYGsNQpomJ.Dzbe', 'admin@hutech.edu.vn', '0900000001');

-- Assign ADMIN role to admin user
INSERT INTO user_role (user_id, role_id) VALUES
(1, 1);

-- Insert Sample User (password: user123 - BCrypt encoded)
INSERT INTO user (id, username, password, email, phone) VALUES
(2, 'user', '$2a$10$N9qo8uLOickgx2ZMRZoMy.MqrqQzBZN0UfGNEsKYGsNQpomJ.Dzbe', 'user@hutech.edu.vn', '0900000002');

-- Assign USER role to user
INSERT INTO user_role (user_id, role_id) VALUES
(2, 2);
