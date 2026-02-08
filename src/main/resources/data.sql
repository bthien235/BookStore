DROP DATABASE IF EXISTS bookstore;
CREATE DATABASE bookstore;


-- Insert Categories
INSERT INTO category (name) VALUES 
('Tiểu thuyết'),
('Khoa học'),
('Lịch sử'),
('Kinh tế'),
('Công nghệ'),
('Tâm lý'),
('Văn học'),
('Thiếu nhi');

-- Insert Books
INSERT INTO book (title, author, price, category_id) VALUES
('Test MOMO payment', 'Bùi Thành Thiên', 100, 1),
('Đắc Nhân Tâm', 'Dale Carnegie', 95000, 4),
('Tư Duy Nhanh Và Chậm', 'Daniel Kahneman', 120000, 6),
('Lược Sử Loài Ngưới', 'Yuval Noah Harari', 135000, 3),
('Clean Code', 'Robert C. Martin', 180000, 5),
('Harry Potter Và Hòn Đá Phù Thủy', 'J.K. Rowling', 110000, 1),
('Những Ngườii Khốn Khổ', 'Victor Hugo', 145000, 7),
('Doraemon Truyện Dài', 'Fujiko F. Fujio', 45000, 8),
('Sapiens', 'Yuval Noah Harari', 140000, 3),
('Nhà Lãnh Đạo Không Chức Danh', 'Robin Sharma', 88000, 4),
('Python Crash Course', 'Eric Matthes', 195000, 5),
('Đọc Vị Bất Kỳ Ai', 'David J. Lieberman', 78000, 6),
('Chiến Tranh Và Hòa Bình', 'Leo Tolstoy', 165000, 7),
('Cậu Bé Mang Pyjama Sọc', 'John Boyne', 65000, 1),
('Bí Mật Tư Duy Triệu Phú', 'T. Harv Eker', 92000, 4);

-- Insert Roles
INSERT INTO role (name, description) VALUES
('ADMIN', 'Quản trị viên'),
('USER', 'Ngườii dùng');

-- Insert Admin User (password: admin123 - BCrypt encoded)
-- Password hash: $2a$10$N9qo8uLOickgx2ZMRZoMy.MqrqQzBZN0UfGNEsKYGsNQpomJ.Dzbe
INSERT INTO user (username, password, email, phone) VALUES
('admin', '$2a$10$N9qo8uLOickgx2ZMRZoMy.MqrqQzBZN0UfGNEsKYGsNQpomJ.Dzbe', 'admin@hutech.edu.vn', '0900000001');

-- Assign ADMIN role to admin user
INSERT INTO user_role (user_id, role_id) VALUES
(1, 1);

-- Insert Sample User (password: user123 - BCrypt encoded)
INSERT INTO user (username, password, email, phone) VALUES
('user', '$2a$10$N9qo8uLOickgx2ZMRZoMy.MqrqQzBZN0UfGNEsKYGsNQpomJ.Dzbe', 'user@hutech.edu.vn', '0900000002');

-- Assign USER role to user
INSERT INTO user_role (user_id, role_id) VALUES
(2, 2);
