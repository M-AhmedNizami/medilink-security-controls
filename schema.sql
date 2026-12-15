-- Run once as root:  mysql -u root -p < schema.sql     (LAB data only)
CREATE DATABASE IF NOT EXISTS medilink_lab;
USE medilink_lab;
CREATE TABLE IF NOT EXISTS patients(id INT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(50), diagnosis VARCHAR(100));
CREATE TABLE IF NOT EXISTS staff(id INT PRIMARY KEY, username VARCHAR(30), password_hash VARCHAR(64));
INSERT INTO patients(name, diagnosis)
  SELECT * FROM (SELECT 'Ali' n, 'Test-Flu' d UNION SELECT 'Sara', 'Test-Asthma') x
  WHERE NOT EXISTS (SELECT 1 FROM patients);
INSERT IGNORE INTO staff VALUES (1, 'lab_admin', SHA2('Dummy@123', 256));

-- ml_full = a badly configured account, ml_limited = least privilege
CREATE USER IF NOT EXISTS 'ml_full'@'localhost' IDENTIFIED BY 'Lab#Full123';
CREATE USER IF NOT EXISTS 'ml_limited'@'localhost' IDENTIFIED BY 'Lab#Limit123';
GRANT SELECT ON medilink_lab.* TO 'ml_full'@'localhost';
GRANT SELECT ON medilink_lab.patients TO 'ml_limited'@'localhost';
