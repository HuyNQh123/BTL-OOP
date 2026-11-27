ALTER TABLE categories ADD COLUMN budget_group VARCHAR(20) NOT NULL DEFAULT 'NEEDS';
UPDATE categories SET budget_group = 'WANTS' WHERE name IN ('Mua sắm & Giải trí', 'Hiếu hỉ & Đám tiệc', 'Mục khác');
UPDATE categories SET budget_group = 'SAVINGS' WHERE name = 'Quỹ dự phòng khẩn cấp';
