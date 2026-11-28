CREATE TABLE IF NOT EXISTS users (
    user_id INT PRIMARY KEY, FOREIGN KEY (user_id) REFERENCES accounts(user_id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL, username VARCHAR(50) NOT NULL,
    phone_number VARCHAR(20) NOT NULL, address VARCHAR(255),
    role VARCHAR(20) NOT NULL CHECK (role = 'CUSTOMER'), active BOOLEAN NOT NULL
) ENGINE=InnoDB
-- next
CREATE TABLE IF NOT EXISTS staff (
    user_id INT PRIMARY KEY, FOREIGN KEY (user_id) REFERENCES accounts(user_id) ON DELETE CASCADE,
    staff_id VARCHAR(20) NOT NULL, name VARCHAR(100) NOT NULL, username VARCHAR(50) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('MANAGER','DELIVERYMAN')), active BOOLEAN NOT NULL
) ENGINE=InnoDB
-- next
CREATE TRIGGER IF NOT EXISTS directory_account_insert AFTER INSERT ON accounts FOR EACH ROW
BEGIN
    IF NEW.deleted_at IS NULL AND NEW.role = 'CUSTOMER' THEN
        INSERT INTO users VALUES (NEW.user_id, NEW.name, NEW.username, NEW.phone_number, NEW.address, NEW.role, NEW.active);
    ELSEIF NEW.deleted_at IS NULL AND NEW.role IN ('MANAGER','DELIVERYMAN') THEN
        INSERT INTO staff VALUES (NEW.user_id, NEW.staff_id, NEW.name, NEW.username, NEW.phone_number, NEW.role, NEW.active);
    END IF;
END
-- next
CREATE TRIGGER IF NOT EXISTS directory_customer_delete AFTER DELETE ON users FOR EACH ROW
UPDATE accounts SET active = FALSE, deleted_at = CURRENT_TIMESTAMP WHERE user_id = OLD.user_id
-- next
CREATE TRIGGER IF NOT EXISTS directory_staff_delete AFTER DELETE ON staff FOR EACH ROW
BEGIN
    UPDATE accounts SET active = FALSE, deleted_at = CURRENT_TIMESTAMP WHERE user_id = OLD.user_id;
    UPDATE orders SET deliveryman_id = NULL, status = 'PENDING' WHERE deliveryman_id = OLD.user_id
        AND status IN ('PENDING','BEING_DELIVERED');
END
-- next
CREATE TRIGGER IF NOT EXISTS directory_customer_edit AFTER UPDATE ON users FOR EACH ROW
BEGIN
    IF NEW.user_id <> OLD.user_id THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Account ID cannot change'; END IF;
    UPDATE accounts SET name = NEW.name, username = NEW.username, phone_number = NEW.phone_number,
        address = NEW.address, active = NEW.active WHERE user_id = OLD.user_id;
END
-- next
CREATE TRIGGER IF NOT EXISTS directory_staff_edit AFTER UPDATE ON staff FOR EACH ROW
BEGIN
    IF NEW.user_id <> OLD.user_id OR NEW.role <> OLD.role THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Account ID and role cannot change'; END IF;
    IF NOT NEW.active AND EXISTS(SELECT 1 FROM orders WHERE deliveryman_id = OLD.user_id AND status = 'BEING_DELIVERED')
        THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Reassign or finish the active delivery first'; END IF;
    UPDATE accounts SET name = NEW.name, username = NEW.username, phone_number = NEW.phone_number,
        staff_id = NEW.staff_id, active = NEW.active WHERE user_id = OLD.user_id;
END
-- next
INSERT INTO users
SELECT a.user_id, a.name, a.username, a.phone_number, a.address, a.role, a.active FROM accounts a
WHERE a.deleted_at IS NULL AND a.role = 'CUSTOMER' AND NOT EXISTS (SELECT 1 FROM users u WHERE u.user_id = a.user_id)
-- next
INSERT INTO staff
SELECT a.user_id, a.staff_id, a.name, a.username, a.phone_number, a.role, a.active FROM accounts a
WHERE a.deleted_at IS NULL AND a.role IN ('MANAGER','DELIVERYMAN') AND NOT EXISTS (SELECT 1 FROM staff s WHERE s.user_id = a.user_id)