-- ========================================================
-- ShopEasy E-Commerce Database Schema
-- Inspired by Meesho & Flipkart
-- ========================================================

-- 1. Create the Database if it doesn't already exist
CREATE DATABASE IF NOT EXISTS shopeasy_db;
USE shopeasy_db;

-- ========================================================
-- 2. Drop existing tables to start fresh (in reverse order of dependencies)
-- ========================================================
DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS cart_items;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS users;

-- ========================================================
-- 3. USERS TABLE
-- Stores both normal customers and admin accounts.
-- ========================================================
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    phone VARCHAR(20),
    address TEXT,
    role VARCHAR(30) NOT NULL DEFAULT 'ROLE_CUSTOMER', -- 'ROLE_CUSTOMER' or 'ROLE_ADMIN'
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ========================================================
-- 4. CATEGORIES TABLE
-- Stores product classifications like Electronics, Fashion, etc.
-- ========================================================
CREATE TABLE categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    image_url VARCHAR(500)
);

-- ========================================================
-- 5. PRODUCTS TABLE
-- Stores all items available for sale.
-- ========================================================
CREATE TABLE products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    price DECIMAL(10, 2) NOT NULL,
    discount_percent INT DEFAULT 0,
    stock_quantity INT NOT NULL DEFAULT 10,
    image_url VARCHAR(500),
    brand VARCHAR(100),
    rating DECIMAL(2, 1) DEFAULT 4.2,
    category_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE SET NULL
);

-- ========================================================
-- 6. CART ITEMS TABLE
-- Stores products added by a user to their cart before checkout.
-- ========================================================
CREATE TABLE cart_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cart_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
);

-- ========================================================
-- 7. ORDERS TABLE
-- Stores placed orders with payment status & delivery details.
-- ========================================================
CREATE TABLE orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    order_status VARCHAR(50) NOT NULL DEFAULT 'PLACED', -- 'PLACED', 'SHIPPED', 'DELIVERED', 'CANCELLED'
    shipping_address TEXT NOT NULL,
    -- Snapshot of cart items so orders retain purchase-time names and prices.
    items_json TEXT,
    razorpay_order_id VARCHAR(100) UNIQUE,
    razorpay_payment_id VARCHAR(100),
    payment_method VARCHAR(50) NOT NULL DEFAULT 'COD',  -- 'COD' or 'RAZORPAY_TEST'
    payment_status VARCHAR(50) NOT NULL DEFAULT 'PENDING', -- 'PENDING', 'PAID', 'FAILED'
    order_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ========================================================
-- 8. ORDER ITEMS TABLE
-- Stores each individual item purchased inside an order.
-- ========================================================
CREATE TABLE order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    price_at_purchase DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_orderitem_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_orderitem_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
);

-- ========================================================
-- 9. SEED DATA (STARTER SAMPLE DATA)
-- Let's populate initial realistic data so your store looks alive!
-- ========================================================

-- Initial Categories
INSERT INTO categories (id, name, description, image_url) VALUES
(1, 'Fashion & Apparel', 'Trendy ethnic wear, western outfits, sarees, shirts & t-shirts', 'https://images.unsplash.com/photo-1489987707025-afc232f7ea0f?w=600'),
(2, 'Electronics & Gadgets', 'Smartphones, smartwatches, wireless earbuds & accessories', 'https://images.unsplash.com/photo-1505740420928-5e560c06d30e?w=600'),
(3, 'Footwear', 'Casual sneakers, sports running shoes, sandals & formal shoes', 'https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=600'),
(4, 'Beauty & Personal Care', 'Skincare, perfumes, makeup kits & grooming essentials', 'https://images.unsplash.com/photo-1522335789203-aabd1fc54bc9?w=600'),
(5, 'Home & Kitchen', 'Cookware, bedsheets, wall clocks & modern home decor', 'https://images.unsplash.com/photo-1513694203232-719a280e022f?w=600');

-- Initial Products
INSERT INTO products (id, title, description, price, discount_percent, stock_quantity, image_url, brand, rating, category_id) VALUES
(1, 'Men Slim Fit Cotton Casual Shirt', '100% breathable cotton shirt, spread collar, full sleeves, perfect for daily office or casual outings.', 799.00, 45, 50, 'https://images.unsplash.com/photo-1602810318383-e386cc2a3ccf?w=600', 'Roadster', 4.3, 1),
(2, 'Women Embroidered Anarkali Kurta Set', 'Rayon printed Anarkali kurta with dupatta & palazzo set. Elegant ethnic design popular on Meesho.', 1199.00, 55, 35, 'https://images.unsplash.com/photo-1583391733956-3750e0ff4e8b?w=600', 'Anouk', 4.5, 1),
(3, 'Wireless Noise Cancelling Earbuds', 'Bluetooth 5.3, 40 hours playtime, deep bass, IPX5 water resistance with fast charging case.', 1499.00, 60, 80, 'https://images.unsplash.com/photo-1590658268037-6bf12165a8df?w=600', 'boAt', 4.4, 2),
(4, 'Smart Fitness Band with AMOLED Display', 'Real-time heart rate monitor, SpO2 tracker, sleep tracker, 120+ sports modes, 14-day battery life.', 2199.00, 30, 40, 'https://images.unsplash.com/photo-1575311373937-040b8e1fd5b6?w=600', 'Noise', 4.1, 2),
(5, 'Lightweight Breathable Running Shoes', 'Mesh upper with flexible EVA sole for superior shock absorption during running, walking, or gym.', 999.00, 50, 60, 'https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=600', 'Asian', 4.2, 3),
(6, 'Natural Vitamin C Face Serum (30ml)', 'Infused with hyaluronic acid and niacinamide for skin brightening, anti-aging, and radiant glow.', 499.00, 40, 100, 'https://images.unsplash.com/photo-1620916566398-39f1143ab7be?w=600', 'Mamaearth', 4.6, 4),
(7, 'Non-Stick Die-Cast Cookware Set (3 Pcs)', 'Includes frying pan, kadai with glass lid, and dosa tawa. PFOA-free ceramic non-stick coating.', 1899.00, 35, 25, 'https://images.unsplash.com/photo-1584990347449-34676449195b?w=600', 'Prestige', 4.3, 5),
(8, 'Analog Men Leather Strap Watch', 'Minimalist white dial with genuine brown leather strap and water-resistant stainless steel case.', 849.00, 50, 45, 'https://images.unsplash.com/photo-1524805444758-089113d48a6d?w=600', 'Fastrack', 4.4, 2);
