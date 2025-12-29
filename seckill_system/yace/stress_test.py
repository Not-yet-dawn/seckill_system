import asyncio
import aiohttp
import time
import json
import random
import os
import csv
try:
    import uvloop
    asyncio.set_event_loop_policy(uvloop.EventLoopPolicy())
except Exception:
    pass

# 压测配置
BASE_URL = "http://127.0.0.1"
# 压测用户数量只能1000
NUM_USERS = 1000
# 每个用户每次请求数量
REQUESTS_PER_USER = 1
#永远必须要开启认证
USE_AUTH = True
TIMEOUT = 15                             # 极致优化：减少超时时间

# 秒杀目标：(sku_id, activity_id)
SECKILL_TARGETS = [("20001", "5001")]

SECKILL_PAYLOADS = {t: json.dumps({"skuId": t[0], "activityId": t[1], "quantity": 1}, separators=(",", ":")).encode("utf-8") for t in SECKILL_TARGETS}

def load_test_users():
    path = os.path.join(os.path.dirname(__file__), "test_users.csv")
    users = []
    try:
        with open(path, "r", newline="", encoding="utf-8") as f:
            reader = csv.DictReader(f)
            for row in reader:
                users.append(row)
    except Exception as e:
        print(f"Error loading test_users.csv: {e}")
    return users

def save_tokens(tokens):
    path = os.path.join(os.path.dirname(__file__), "tokens.csv")
    try:
        with open(path, "w", newline="", encoding="utf-8") as f:
            writer = csv.DictWriter(f, fieldnames=["userId", "token", "username"])
            writer.writeheader()
            for t in tokens:
                writer.writerow({
                    "userId": t["user_id"],
                    "token": t["token"],
                    "username": t["username"]
                })
        print(f"Saved {len(tokens)} tokens to tokens.csv")
    except Exception as e:
        print(f"Error saving tokens.csv: {e}")

def load_tokens(limit):
    path = os.path.join(os.path.dirname(__file__), "tokens.csv")
    users = []
    try:
        if not os.path.exists(path):
            return []
        with open(path, "r", newline="", encoding="utf-8") as f:
            reader = csv.DictReader(f)
            for row in reader:
                user_id = row.get("userId")
                token = row.get("token")
                if user_id and token:
                    users.append({"user_id": user_id, "token": token, "username": row.get("username")})
                    if len(users) >= limit:
                        break
    except Exception as e:
        print(f"Error loading tokens: {e}")
        return []
    return users

async def login(session, username, password, semaphore):
    async with semaphore:
        url = f"{BASE_URL}/auth/login"
        payload = {"username": username, "password": password}
        try:
            async with session.post(url, json=payload, timeout=15) as response:
                if response.status == 200:
                    data = await response.json()
                    return {
                        "token": data['data']['accessToken'],
                        "user_id": data['data']['userId'],
                        "username": username
                    }
                else:
                    text = await response.text()
                    print(f"Login failed for {username}: {response.status} - {text[:100]}")
                    return None
        except Exception as e:
            print(f"Login exception for {username}: {str(e)}")
            return None

async def seckill(session, user_info, sku_id, activity_id, semaphore, start_event=None):
    async with semaphore:
        url = f"{BASE_URL}/seckill/order/seckill"
        headers = {"Content-Type": "application/json"}
        headers["X-User-Id"] = user_info['user_id']
        if USE_AUTH:
            headers["Authorization"] = f"Bearer {user_info['token']}"
        if start_event is not None:
            await start_event.wait()
        payload_bytes = SECKILL_PAYLOADS.get((sku_id, activity_id))
        if payload_bytes is None:
            payload_bytes = json.dumps({"skuId": sku_id, "activityId": activity_id, "quantity": 1}, separators=(",", ":")).encode("utf-8")
        start_time = time.perf_counter()
        try:
            async with session.post(url, data=payload_bytes, headers=headers, timeout=TIMEOUT, allow_redirects=False) as response:
                status = response.status
                latency = time.perf_counter() - start_time
                if "application/json" in response.headers.get("Content-Type", ""):
                    try:
                        resp_json = await response.json()
                        return status, resp_json, latency
                    except Exception as e:
                        resp_text = await response.text()
                        return status, {"msg": f"JSON parse error: {str(e)}, text: {resp_text[:200]}"}, latency
                else:
                    resp_text = await response.text()
                    return status, {"msg": f"Non-JSON response: {resp_text[:200]}"}, latency
        except Exception as e:
            return 500, {"msg": f"Exception: {str(e)}"}, time.perf_counter() - start_time

async def run_stress_test():
    print(f"--- Phase 1: {'Logging in' if USE_AUTH else 'Preparing'} {NUM_USERS} users ---")
    # 并发控制：登录和下单分别使用不同的信号量
    login_semaphore = asyncio.Semaphore(2000)   # 极致优化：进一步增大登录并发
    seckill_semaphore = asyncio.Semaphore(5000) # 极致优化：进一步增大秒杀并发
    connector = aiohttp.TCPConnector(
        limit=0,                         # 极致优化：无限制连接数
        limit_per_host=0,                # 极致优化：无限制每主机连接数
        enable_cleanup_closed=True, 
        ttl_dns_cache=600, 
        ssl=False,
        force_close=False,
        keepalive_timeout=30             # 极致优化：减少keepalive超时
    )
    timeout = aiohttp.ClientTimeout(total=None, sock_connect=1, sock_read=TIMEOUT) # 极致优化：减少连接超时
    async with aiohttp.ClientSession(connector=connector, timeout=timeout, cookie_jar=aiohttp.DummyCookieJar(), trust_env=False) as session:
        valid_users = []
        if USE_AUTH:
            # 1. 尝试从 tokens.csv 加载
            valid_users = load_tokens(NUM_USERS)
            
            # 2. 如果 tokens.csv 不足，则从 test_users.csv 登录获取
            if len(valid_users) < NUM_USERS:
                print(f"Tokens in tokens.csv ({len(valid_users)}) less than NUM_USERS ({NUM_USERS}), logging in...")
                test_users = load_test_users()
                login_tasks = []
                # 只登录还没获取 token 的用户，或者全部重新登录
                # 这里简单处理，全部重新登录并更新 tokens.csv
                for user in test_users[:NUM_USERS]:
                    login_tasks.append(login(session, user['username'], user['password'], login_semaphore))
                
                user_infos = await asyncio.gather(*login_tasks)
                valid_users = [u for u in user_infos if u is not None]
                
                # 保存新获取的 token
                if valid_users:
                    save_tokens(valid_users)
            
            print(f"Login/Token ready: {len(valid_users)}/{NUM_USERS}")
        else:
            for i in range(1, NUM_USERS + 1):
                valid_users.append({"user_id": f"{i}"})

        if USE_AUTH and not valid_users:
            print("No valid users, exiting.")
            return

        if USE_AUTH:
            print(f"\n--- Phase 2: Warming up Gateway Cache for ALL users ---")
            warmup_semaphore = asyncio.Semaphore(100)
            warmup_tasks = []
            sku_id, activity_id = SECKILL_TARGETS[0]
            for user in valid_users: 
                warmup_tasks.append(seckill(session, user, "99999", activity_id, warmup_semaphore))
            await asyncio.gather(*warmup_tasks)
            await asyncio.sleep(1)

        print(f"\n--- Phase 3: Starting Seckill Stress Test ({len(valid_users)} users, {REQUESTS_PER_USER} requests/user) ---")
        
        seckill_tasks = []
        start_event = asyncio.Event()
        for user in valid_users:
            for _ in range(REQUESTS_PER_USER):
                if len(SECKILL_TARGETS) == 1:
                    sku_id, activity_id = SECKILL_TARGETS[0]
                else:
                    sku_id, activity_id = random.choice(SECKILL_TARGETS)
                seckill_tasks.append(seckill(session, user, sku_id, activity_id, seckill_semaphore, start_event))

        # 开始计时
        start_time = time.perf_counter()
        start_event.set()
        results = await asyncio.gather(*seckill_tasks)
        end_time = time.perf_counter()
        
        total_time = end_time - start_time
        
        success_count = 0
        error_reasons = {}
        latencies = []
        
        for status, resp, latency in results:
            latencies.append(latency)
            if status == 200 and resp.get('code') == 200:
                success_count += 1
            else:
                msg = resp.get('msg') if isinstance(resp, dict) else str(resp)
                if status != 200:
                    msg = f"HTTP {status}: {msg}"
                error_reasons[msg] = error_reasons.get(msg, 0) + 1
        
        print("\n--- Error Summary ---")
        for msg, count in error_reasons.items():
            print(f"{msg}: {count}")

        print("\n--- Stress Test Results (Seckill Phase Only) ---")
        print(f"Total Requests: {len(results)}")
        print(f"Successful Requests: {success_count}")
        print(f"Failed Requests: {len(results) - success_count}")
        print(f"Execution Time: {total_time:.4f} seconds")
        
        if total_time > 0:
            qps = len(results) / total_time
            print(f"QPS: {qps:.2f}")
        
        if latencies:
            print(f"Average Latency: {sum(latencies) / len(latencies):.4f} seconds")
            print(f"P95 Latency: {sorted(latencies)[int(len(latencies)*0.95)]:.4f} seconds")
            print(f"Max Latency: {max(latencies):.4f} seconds")
            print(f"Min Latency: {min(latencies):.4f} seconds")

if __name__ == "__main__":
    asyncio.run(run_stress_test())
