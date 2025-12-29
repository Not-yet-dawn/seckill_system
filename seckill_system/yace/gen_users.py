import csv
import os

def generate_users(count):
    # 确保目录存在
    os.makedirs('yace', exist_ok=True)
    os.makedirs('conf/mysql', exist_ok=True)

    csv_path = 'yace/test_users.csv'
    sql_path = 'conf/mysql/init-users.sql'
    
    password_plain = '123456'
    # 与 seckill-users.sql 一致的 bcrypt hash
    password_hash = '$2b$10$ES5zNQhf4mlZ4k8ghycFaOuaXpD29eRo7idjnuwboLlO1Kqj9szsG'

    print(f"Generating {count} users...")

    # 1. 生成 CSV 文件 (用于压测)
    with open(csv_path, 'w', newline='') as f:
        writer = csv.writer(f)
        writer.writerow(['username', 'password'])
        for i in range(1, count + 1):
            username = f'testuser{i:04d}'
            writer.writerow([username, password_plain])

    # 2. 生成 SQL 文件 (用于数据库初始化)
    with open(sql_path, 'w', encoding='utf-8') as f:
        f.write("USE seckill_system;\n\n")
        f.write("-- 清理旧用户数据\n")
        f.write("DELETE FROM user WHERE username LIKE 'testuser%';\n\n")
        f.write("-- 批量插入用户数据\n")
        f.write("INSERT INTO user (id, username, email, phone, password) VALUES\n")
        
        values = []
        for i in range(1, count + 1):
            username = f'testuser{i:04d}'
            email = f'{username}@example.com'
            phone = f'138{i:08d}'
            values.append(f"({i}, '{username}', '{email}', '{phone}', '{password_hash}')")
            
            # 每 500 条记录写一次，防止单条 INSERT 过长
            if i % 500 == 0 or i == count:
                f.write(",\n".join(values))
                if i == count:
                    f.write(";\n")
                else:
                    f.write(";\n\nINSERT INTO user (id, username, email, phone, password) VALUES\n")
                values = []

    print(f"Successfully generated:")
    print(f"  - CSV: {csv_path}")
    print(f"  - SQL: {sql_path}")

if __name__ == '__main__':
    generate_users(1000)
