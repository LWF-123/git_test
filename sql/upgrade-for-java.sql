-- 在已有的 guahaodb 上执行（MySQL 8.0+）。
-- 作用：补上 Java 端需要的字段，并写入演示账号。
-- 注意：这是给“已经按原脚本建好表”的数据库用的升级脚本；全新数据库请先建 user_info 再建 register。
USE guahaodb;

-- 1. user_info：增加角色和关联医生（role 是 MySQL 保留字，必须加反引号）
ALTER TABLE user_info
    ADD COLUMN `role` VARCHAR(10) NOT NULL DEFAULT 'PATIENT'
        COMMENT '角色：ADMIN/DOCTOR/PATIENT' AFTER password,
    ADD COLUMN doc_id INT NULL
        COMMENT '医生账号关联的 doctor.doc_id' AFTER `role`;

ALTER TABLE user_info
    ADD CONSTRAINT fk_user_info_doctor FOREIGN KEY (doc_id) REFERENCES doctor (doc_id);

-- 2. register：增加号别、排队序号、排队号
ALTER TABLE `register`
    ADD COLUMN reg_type TINYINT NOT NULL DEFAULT 3
        COMMENT '号别：1急诊 2专家 3普通' AFTER is_pay,
    ADD COLUMN queue_seq INT NULL
        COMMENT '同医生、同日期、同号别下的排队序号' AFTER reg_type,
    ADD COLUMN queue_no VARCHAR(10) NULL
        COMMENT '排队号，如 E001/X001/P001' AFTER queue_seq;

-- 3. 挂号状态改为 Java 端的 6 种状态（原来是 4 种）
-- 如果库里已有旧数据，先按旧含义迁移：2已就诊->3，3已取消->4，4已过期->6
UPDATE `register`
SET reg_status = CASE reg_status
    WHEN 2 THEN 3
    WHEN 3 THEN 4
    WHEN 4 THEN 6
    ELSE reg_status
END;

ALTER TABLE `register`
    MODIFY COLUMN reg_status TINYINT DEFAULT 1
        COMMENT '1待就诊 2正在接诊 3已就诊 4已取消 5已过号 6已过期';

-- 4. 演示账号（密码按课程演示用明文；正式环境请自行加密）
INSERT IGNORE INTO user_info (account, password, user_name, `role`, doc_id)
VALUES ('admin', 'admin123', '系统管理员', 'ADMIN', NULL);

INSERT IGNORE INTO user_info (account, password, user_name, `role`, doc_id)
SELECT CONCAT('doctor', doc_id), '123456', doc_name, 'DOCTOR', doc_id
FROM doctor;

INSERT IGNORE INTO user_info (account, password, user_name, `role`, doc_id)
VALUES
    ('patient1', '123456', '张三', 'PATIENT', NULL),
    ('patient2', '123456', '李四', 'PATIENT', NULL),
    ('patient3', '123456', '王五', 'PATIENT', NULL);
