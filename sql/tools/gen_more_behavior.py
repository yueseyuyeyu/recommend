# -*- coding: utf-8 -*-
"""在现有商品目录上定向扩充「用户 + 行为」，用于提升协同过滤的交互密度。

与 gen_bulk_data.py 的区别：
- 不新增商品：5000 个商品已经够多，真正稀缺的是每个商品上的交互量；
- 用户与行为从当前 MAX(id)+1 起编号，文件头附带按 id 区间回滚的语句；
- 行为按「偏好一级类目」聚集（85% 在偏好类目内），让 UserCF 的邻居更可区分。

本轮扩容实际使用的三批参数（固定种子，可原样重放）：
    # 第一轮：+1000 用户 × 120~180 行为（1-2 个偏好一级类目）
    python gen_more_behavior.py --users 1000 --min-behaviors 120 --max-behaviors 180 \
        --seed 20261217 --out sql/migration/V15__scale_users_behaviors.sql
    # 第二轮：同规模再来一批
    python gen_more_behavior.py --users 1000 --min-behaviors 120 --max-behaviors 180 \
        --seed 20261218 --out sql/migration/V16__scale_users_behaviors_r2.sql
    # 第三轮：+500 重度用户，每人 280~320 行为，单偏好类目、探索 10%
    python gen_more_behavior.py --users 500 --min-behaviors 280 --max-behaviors 320 \
        --secondary-prob 0 --explore-ratio 0.10 --seed 20261219 \
        --out sql/migration/V17__scale_heavy_users.sql
"""

import argparse
import io
import os
import random
import subprocess
from datetime import datetime, timedelta

MYSQL = r"D:\mysql\mysql-8.0.27-winx64\bin\mysql.exe"
DB = "recommend_db"
DEFAULT_OUT = r"D:\桌面\商品推荐系统\sql\migration\V15__scale_users_behaviors.sql"

BEHAVIORS = [
    ("VIEW", 1.0, 0.55),
    ("CLICK", 2.0, 0.25),
    ("CART", 3.0, 0.12),
    ("PURCHASE", 5.0, 0.08),
]


def mysql_query(sql):
    result = subprocess.run(
        [MYSQL, "--default-character-set=utf8mb4", "-u", "root",
         "-p" + os.environ["DB_PASSWORD"], DB, "-N", "-e", sql],
        capture_output=True, text=True, encoding="utf-8",
    )
    if result.returncode != 0:
        raise RuntimeError(result.stderr)
    return [line.split("\t") for line in result.stdout.strip().split("\n") if line]


def next_id(table):
    return int(mysql_query(f"SELECT COALESCE(MAX(id), 0) FROM `{table}`;")[0][0]) + 1


def pick_behavior_type(rnd):
    r = rnd.random()
    acc = 0.0
    for code, weight, prob in BEHAVIORS:
        acc += prob
        if r <= acc:
            return code, weight
    return BEHAVIORS[-1][0], BEHAVIORS[-1][1]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--users", type=int, default=1000, help="新增用户数")
    parser.add_argument("--min-behaviors", type=int, default=120)
    parser.add_argument("--max-behaviors", type=int, default=180)
    parser.add_argument("--days", type=int, default=30, help="行为时间落在最近多少天内")
    parser.add_argument("--secondary-prob", type=float, default=0.40, help="选第二个偏好一级类目的概率")
    parser.add_argument("--explore-ratio", type=float, default=0.15, help="偏好类目之外的探索比例")
    parser.add_argument("--seed", type=int, default=20261217)
    parser.add_argument("--out", default=DEFAULT_OUT)
    args = parser.parse_args()

    rnd = random.Random(args.seed)

    rows = mysql_query(
        "SELECT p.id, c1.id, c1.name FROM product p "
        "JOIN category c3 ON c3.id = p.category_id "
        "JOIN category c2 ON c2.id = c3.parent_id "
        "JOIN category c1 ON c1.id = c2.parent_id "
        "WHERE p.is_deleted = 0 AND p.status = 1 ORDER BY p.id;"
    )
    products = [(int(r[0]), int(r[1])) for r in rows]
    if not products:
        raise SystemExit("没有可用的在售商品")

    by_top = {}
    for pid, top in products:
        by_top.setdefault(top, []).append(pid)
    top_ids = sorted(by_top.keys())

    user_start = next_id("user")
    behavior_start = next_id("behavior")

    lines = []
    add = lines.append

    add("-- =============================================================")
    add("-- V15 扩容：在现有 5000 商品上补充用户与行为，提升交互密度")
    add("-- 由 sql/tools/gen_more_behavior.py 生成，请勿手改")
    add("--")
    add(f"-- 新增用户 {args.users} 个、行为 {args.users} × {args.min_behaviors}~{args.max_behaviors} 条")
    add("-- 回滚（按 id 区间精确删除，不影响原有数据）：")
    add(f"--   DELETE FROM `behavior` WHERE id >= {behavior_start};")
    add(f"--   DELETE FROM `user`     WHERE id >= {user_start};")
    add("-- =============================================================")
    add("")
    add("USE recommend_db;")
    add("")

    # ---------------- 用户 ----------------
    add(f"-- ---------- 1. 用户：新增 {args.users} 个（密码统一为 123456） ----------")
    password_hash = "$2a$10$8TKuT7SfLZjroCXlnqMi0eAyhWuawgDWkGo7bf1i3EwXtk7WdXy2e"
    ubatch = []
    user_ids = []
    for i in range(args.users):
        uid = user_start + i
        username = f"scale{uid:04d}"
        nickname = f"用户{uid:04d}"
        email = f"{username}@example.com"
        ubatch.append(
            f"({uid},'{username}','{password_hash}','{nickname}','{email}',"
            f"NULL,NULL,NULL,1,1,NOW(),NOW(),NOW())"
        )
        user_ids.append(uid)
        if len(ubatch) >= 200:
            add("INSERT INTO `user` (`id`,`username`,`password_hash`,`nickname`,`email`,"
                "`phone`,`address`,`avatar`,`role`,`status`,`last_login_time`,"
                "`create_time`,`update_time`) VALUES")
            add(",\n".join(ubatch) + ";")
            ubatch = []
    if ubatch:
        add("INSERT INTO `user` (`id`,`username`,`password_hash`,`nickname`,`email`,"
            "`phone`,`address`,`avatar`,`role`,`status`,`last_login_time`,"
            "`create_time`,`update_time`) VALUES")
        add(",\n".join(ubatch) + ";")
    add("")

    # ---------------- 行为 ----------------
    add("-- ---------- 2. 行为：每人集中在 1-2 个偏好一级类目内 ----------")
    now = datetime.now()
    bbatch = []
    bid = behavior_start
    total_behaviors = 0
    all_products = [p[0] for p in products]

    for uid in user_ids:
        primary = rnd.choice(top_ids)
        preferred = [primary]
        if rnd.random() < args.secondary_prob and len(top_ids) > 1:
            preferred.append(rnd.choice([t for t in top_ids if t != primary]))

        pool = []
        for top in preferred:
            pool.extend(by_top[top])

        count = rnd.randint(args.min_behaviors, args.max_behaviors)
        chosen = set()
        attempts = 0
        max_attempts = count * 10
        while len(chosen) < count and attempts < max_attempts:
            attempts += 1
            target = rnd.choice(all_products) if rnd.random() < args.explore_ratio else rnd.choice(pool)
            if target in chosen:
                continue
            chosen.add(target)

            code, weight = pick_behavior_type(rnd)
            days_ago = (rnd.random() ** 1.2) * args.days
            created = now - timedelta(days=days_ago, seconds=rnd.randint(0, 86399))
            bbatch.append(
                f"({bid},{uid},{target},'{code}',{weight},NULL,"
                f"'{created.strftime('%Y-%m-%d %H:%M:%S')}')"
            )
            bid += 1
            total_behaviors += 1

            if len(bbatch) >= 500:
                add("INSERT INTO `behavior` (`id`,`user_id`,`product_id`,"
                    "`behavior_type`,`weight`,`rating`,`created_at`) VALUES")
                add(",\n".join(bbatch) + ";")
                bbatch = []

    if bbatch:
        add("INSERT INTO `behavior` (`id`,`user_id`,`product_id`,"
            "`behavior_type`,`weight`,`rating`,`created_at`) VALUES")
        add(",\n".join(bbatch) + ";")
    add("")
    add("-- ---------- 统计 ----------")
    add("SELECT (SELECT COUNT(*) FROM `product`)   AS products,")
    add("       (SELECT COUNT(*) FROM `user`)      AS users,")
    add("       (SELECT COUNT(*) FROM `behavior`)  AS behaviors;")

    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with io.open(args.out, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")

    print(f"已生成 {args.out}")
    print(f"  用户 {args.users}（id {user_start} ~ {user_start + args.users - 1}）")
    print(f"  行为 {total_behaviors}（id {behavior_start} ~ {bid - 1}）")
    print(f"  文件行数 {len(lines)}")


if __name__ == "__main__":
    main()
