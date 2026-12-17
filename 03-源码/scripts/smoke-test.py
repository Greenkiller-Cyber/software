#!/usr/bin/env python3
"""FitMate 端到端冒烟测试（答辩 / 自查用）。

    python scripts/smoke-test.py
    python scripts/smoke-test.py --base http://127.0.0.1:9080

它做一件 JUnit 做不到的事：**真的走 HTTP 打一遍服务**。单测覆盖的是应用层的分支，
但"注解写错、拦截器漏配、JSON 序列化不对、数据库约束对不上"只有打真接口才会暴露 ——
这一类问题在 JUnit 里全是绿的，在上线时全是红的。

覆盖 17 条主流程（对应说明书 §7.9 的验证表）：

  1. 健康检查            10. 教练点评（FR-19）
  2. 三角色登录          11. 带训/答疑申请四态流转（FR-20）
  3. 动作库读取          12. 管理员总览与审核队列
  4. 计划与完成度        13. 周报批量生成（管理员手动触发）
  5. 开练 → 记组 → 结束  14. 会员选模板生成计划（个性化）
  6. 训练笔记 1:1        15. 教练建 / 改 / 删模板
  7. 容量与肌群平衡      16. 管理员动作库增删改
  8. 周报生成            17. 越权拦截（会员不能动动作库 / 模板）
  9. 站内信

断言口径：只看"业务语义是否成立"（状态码 + 关键字段），不比对具体数值 ——
数值跟着演示数据变，写死会让这份脚本三天后就没人敢跑。
"""

import argparse
import json
import sys
import urllib.error
import urllib.request
import uuid
from datetime import date, timedelta

BASE = "http://127.0.0.1:9080"
PASSWORD = "fitmate123"
RESULTS = []


def call(method, path, token=None, body=None, base=None):
    url = (base or BASE) + path
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json; charset=utf-8")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            raw = resp.read().decode("utf-8")
            return resp.status, (json.loads(raw) if raw else {})
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        try:
            return e.code, json.loads(raw) if raw else {}
        except json.JSONDecodeError:
            return e.code, {"raw": raw}


def step(name, ok, detail=""):
    RESULTS.append((name, ok, detail))
    print("%s %-26s %s" % ("[PASS]" if ok else "[FAIL]", name, detail))


def login(phone):
    status, body = call("POST", "/api/v1/auth/login", body={"phone": phone, "password": PASSWORD})
    if status != 200:
        raise SystemExit("登录失败（%s）：%s —— 服务起来了吗？种子数据灌了吗？"
                         % (status, body.get("message")))
    return body["data"]["token"]


def main():
    global BASE
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default=BASE)
    args = parser.parse_args()
    BASE = args.base.rstrip("/")

    print("目标：%s\n" % BASE)

    # 1. 健康检查
    status, body = call("GET", "/api/v1/health")
    step("健康检查", status == 200 and body["data"].get("status") == "UP",
         "app=" + str(body["data"].get("app", "?")))

    # 2. 三角色登录
    member = login("13800000101")   # 王明宇（增肌）
    coach = login("13800000201")    # 张俊杰（力量举专项）
    admin = login("13800000301")    # 管理员
    step("三角色登录", all([member, coach, admin]), "MEMBER / COACH / ADMIN")

    # 3. 动作库
    status, body = call("GET", "/api/v1/exercises", member)
    exercises = body.get("data") or []
    step("动作库读取", status == 200 and len(exercises) >= 12,
         "%d 个动作，含肌群字段=%s" % (len(exercises), "muscleGroup" in (exercises[0] if exercises else {})))

    # 4. 会员选模板生成计划（个性化：不同模板产出不同目标与动作）
    #    先清场：上一轮若留下 ACTIVE 计划，这里会 409（脚本要能重复跑）
    s_cur, cur = call("GET", "/api/v1/plans/current", member)
    if s_cur == 200 and cur.get("data", {}).get("id"):
        call("POST", "/api/v1/plans/%s/abandon" % cur["data"]["id"], member)

    s_tpls, tpls = call("GET", "/api/v1/templates", member)
    templates = tpls.get("data") or []
    chosen = (next((x for x in templates if x.get("goal") == "FAT_LOSS"), None)
              or (templates[0] if templates else None))
    plan_ok = False
    plan = {}
    detail = "模板数=%d" % len(templates)
    if chosen:
        s_gen, generated = call("POST", "/api/v1/plans?templateId=%s" % chosen["id"], member)
        plan = generated.get("data") or {}
        plan_ok = (s_gen == 200 and plan.get("goal") == chosen["goal"]
                   and plan.get("templateName") == chosen["name"])
        detail = "选《%s》→ 目标 %s / %s 个训练日" % (
            chosen["name"], plan.get("goal"), len(plan.get("days") or []))
    step("会员选模板生成计划", plan_ok, detail)

    # 4b. 计划完成度（依赖上面这份计划）
    status2, prog = call("GET", "/api/v1/plans/current/progress", member)
    step("计划与完成度", status2 == 200 and prog.get("data", {}).get("totalWeeks") == 4,
         "weeks=%s" % (prog.get("data", {}).get("totalWeeks") if status2 == 200 else "-"))

    # 5. 开练 → 记组 → 结束
    exercise_id = exercises[0]["id"] if exercises else 1
    status, body = call("POST", "/api/v1/sessions", member)
    session_id = body.get("data", {}).get("id")
    ok_start = status == 200 and session_id

    ok_sets = True
    for idx in (1, 2):
        s, b = call("POST", "/api/v1/sessions/%s/sets" % session_id, member, {
            "exerciseId": exercise_id, "setIndex": idx, "weightKg": 40, "reps": 10,
            "rpe": 7, "clientToken": str(uuid.uuid4()),
        })
        ok_sets = ok_sets and s == 200
    # 幂等：同一个 clientToken 再发一次，不应多记一组
    token = str(uuid.uuid4())
    call("POST", "/api/v1/sessions/%s/sets" % session_id, member, {
        "exerciseId": exercise_id, "setIndex": 3, "weightKg": 40, "reps": 10,
        "rpe": 7, "clientToken": token})
    s, dup = call("POST", "/api/v1/sessions/%s/sets" % session_id, member, {
        "exerciseId": exercise_id, "setIndex": 3, "weightKg": 40, "reps": 10,
        "rpe": 7, "clientToken": token})
    ok_idempotent = s == 200 and dup.get("data", {}).get("duplicated") is True

    s, fin = call("POST", "/api/v1/sessions/%s/finish" % session_id, member)
    ok_finish = s == 200 and fin.get("data", {}).get("status") == "FINISHED"
    step("开练→记组→结束", ok_start and ok_sets and ok_finish,
         "session=%s 时长=%ss，重复 token 被识别=%s"
         % (session_id, fin.get("data", {}).get("durationSec"), ok_idempotent))
    if not ok_idempotent:
        step("记组幂等", False, "同一 clientToken 重复提交被当成新组——幂等键失效")

    # 5b. 训练笔记（FR-16）
    s, note = call("PUT", "/api/v1/sessions/%s/note" % session_id, member,
                   {"note": "冒烟脚本写入的笔记", "photoUrls": []})
    s2, read_back = call("GET", "/api/v1/sessions/%s/note" % session_id, member)
    step("训练笔记 1:1", s == 200 and s2 == 200
         and read_back.get("data", {}).get("note") == "冒烟脚本写入的笔记", "覆盖写可读回")

    # 6. 容量与肌群平衡
    today = date.today()
    s, series = call("GET", "/api/v1/stats/tonnage?from=%s&to=%s"
                     % (today - timedelta(days=6), today), member)
    s2, balance = call("GET", "/api/v1/stats/muscle-balance", member)
    groups = balance.get("data", {}).get("groups") or []
    step("容量与肌群平衡", s == 200 and s2 == 200 and len(groups) == 6,
         "%d 天序列 / %d 个肌群 / 均衡指数=%s"
         % (len(series.get("data", {}).get("points") or []), len(groups),
            balance.get("data", {}).get("balanceIndex")))

    # 7. 周报
    monday = today - timedelta(days=today.weekday())
    s, report = call("GET", "/api/v1/reports/weekly/%s" % monday, member)
    step("周报生成", s in (200, 201, 404), "weekStart=%s 状态=%s" % (monday, s))

    # 8. 站内信
    s, mails = call("GET", "/api/v1/notifications", member)
    s2, unread = call("GET", "/api/v1/notifications/unread-count", member)
    step("站内信", s == 200 and s2 == 200,
         "%d 条，未读 %s" % (len(mails.get("data") or []), unread.get("data")))

    # 9. 教练授权与学员汇总（C1：授权范围裁剪）
    s, members = call("GET", "/api/v1/coach/members", coach)
    member_rows = members.get("data") or []
    summary_ok = False
    scope = "-"
    if member_rows:
        target = member_rows[0]
        s2, summary = call("GET", "/api/v1/coach/members/%s/summary" % target["memberId"], coach)
        summary_ok = s2 == 200
        scope = summary.get("data", {}).get("scope", "-")
    step("教练授权与汇总", s == 200 and summary_ok, "%d 名学员，可见范围=%s" % (len(member_rows), scope))

    # 10. 教练点评（FR-19）
    s, comment = call("POST", "/api/v1/coach/comments", coach, {
        "memberId": 1, "targetType": "SESSION", "targetId": session_id,
        "rating": 4.5, "content": "冒烟脚本：节奏可以，下次把离心放慢。",
    })
    s2, mine = call("GET", "/api/v1/coach/comments/mine", member)
    step("教练点评", s == 200 and s2 == 200, "点评 %d 条" % len(mine.get("data") or []))

    # 11. 带训/答疑申请四态流转（FR-20）
    s, created = call("POST", "/api/v1/coach/requests", member, {
        "coachId": 10, "type": "QA", "title": "冒烟脚本：申请流转",
        "content": "这条由 scripts/smoke-test.py 创建，会被走完接单与完成。",
    })
    rid = created.get("data", {}).get("id")
    ok_create = s == 200 and created.get("data", {}).get("status") == "PENDING"
    s_inbox, inbox = call("GET", "/api/v1/coach/requests/inbox", coach)
    ok_inbox = s_inbox == 200 and any(r["id"] == rid for r in inbox.get("data") or [])
    s_accept, accepted = call("POST", "/api/v1/coach/requests/%s/accept" % rid, coach)
    s_complete, completed = call("POST", "/api/v1/coach/requests/%s/complete" % rid, coach,
                                 {"reply": "收到，已排进本周计划。"})
    s_mine, mine_requests = call("GET", "/api/v1/coach/requests/mine", member)
    step("申请四态流转", ok_create and ok_inbox
         and accepted.get("data", {}).get("status") == "ACCEPTED"
         and completed.get("data", {}).get("status") == "COMPLETED"
         and s_mine == 200,
         "PENDING→ACCEPTED→COMPLETED，request=%s" % rid)

    # 12. 管理员总览与审核队列
    s, overview = call("GET", "/api/v1/admin/overview", admin)
    s2, queue = call("GET", "/api/v1/audits", admin)
    data = overview.get("data") or {}
    step("管理员总览与队列",
         s == 200 and s2 == 200 and data.get("memberCount", 0) > 0,
         "会员 %s / 教练 %s / 待审 %s"
         % (data.get("memberCount"), data.get("coachCount"), data.get("pendingAuditCount")))

    # 13. 周报批量生成（管理员手动触发，幂等）
    s, batch = call("POST", "/api/v1/admin/reports/batch", admin)
    body = batch.get("data") or {}
    s_forbidden, _ = call("POST", "/api/v1/admin/reports/batch", member)
    s_bad, _ = call("POST", "/api/v1/admin/reports/batch?weekStart=2026-13-40", admin)
    step("周报批量生成（管理员）",
         s == 200 and body.get("count", -1) >= 0 and s_forbidden == 403 and s_bad == 400,
         "weekStart=%s 生成 %s 份；会员调用 %s；非法日期 %s"
         % (body.get("weekStart"), body.get("count"), s_forbidden, s_bad))

    # 15. 教练建 / 改 / 删模板（教练端从"只能看"变成"能维护"）
    s_owned, owned = call("GET", "/api/v1/templates/owned", coach)
    s_new, created_tpl = call("POST", "/api/v1/templates", coach, {
        "name": "冒烟脚本·临时模板", "description": "由 smoke-test.py 创建，跑完即删",
        "goal": "HYPERTROPHY", "daysPerWeek": 2,
        "items": [
            {"dayIndex": 1, "orderNo": 1, "exerciseId": exercises[0]["id"], "sets": 3, "reps": 10, "restSec": 90},
            {"dayIndex": 2, "orderNo": 1, "exerciseId": exercises[-1]["id"], "sets": 3, "reps": 12, "restSec": 60},
        ],
    })
    new_id = created_tpl.get("data", {}).get("id")
    ok_create_tpl = s_new == 200 and created_tpl.get("data", {}).get("status") == "DRAFT"
    s_upd, updated_tpl = call("PUT", "/api/v1/templates/%s" % new_id, coach, {
        "name": "冒烟脚本·临时模板（已改）", "description": "改过一次",
        "daysPerWeek": 2,
        "items": [
            {"dayIndex": 1, "orderNo": 1, "exerciseId": exercises[0]["id"], "sets": 4, "reps": 8, "restSec": 120},
            {"dayIndex": 2, "orderNo": 1, "exerciseId": exercises[-1]["id"], "sets": 3, "reps": 12, "restSec": 60},
        ],
    })
    s_del, _ = call("DELETE", "/api/v1/templates/%s" % new_id, coach)
    step("教练建改删模板",
         s_owned == 200 and ok_create_tpl and s_upd == 200 and s_del == 200
         and updated_tpl.get("data", {}).get("itemCount") == 2,
         "草稿 #%s：新建→改→删；我的模板 %d 个" % (new_id, len(owned.get("data") or [])))

    # 16. 管理员动作库增删改（动作库从"写死 12 条"变成可维护）
    #     脚本要能重复跑：先按名字找回上一轮建的那条，找不到才新建
    SMOKE_EX = "冒烟脚本·临时动作"
    s_ex_list0, ex_list0 = call("GET", "/api/v1/exercises?includeDisabled=true", admin)
    existing = next((e for e in (ex_list0.get("data") or []) if e.get("name") == SMOKE_EX
                     or e.get("name") == SMOKE_EX + "（已改）"), None)
    if existing:
        ex_id, s_ex_new = existing["id"], 200
        call("POST", "/api/v1/exercises/%s/enable" % ex_id, admin)
    else:
        s_ex_new, ex_created = call("POST", "/api/v1/exercises", admin, {
            "name": SMOKE_EX, "muscleGroup": "CORE", "equipment": "BODYWEIGHT",
            "difficulty": 2, "tips": "跑完脚本会被停用",
        })
        ex_id = ex_created.get("data", {}).get("id")

    s_ex_upd, _ = call("PUT", "/api/v1/exercises/%s" % ex_id, admin, {
        "name": SMOKE_EX + "（已改）", "muscleGroup": "CORE", "equipment": "BODYWEIGHT",
        "difficulty": 3, "tips": "改过一次",
    })
    s_ex_del, _ = call("DELETE", "/api/v1/exercises/%s" % ex_id, admin)
    s_ex_list, ex_list = call("GET", "/api/v1/exercises?includeDisabled=true", admin)
    rows = [e for e in (ex_list.get("data") or []) if e.get("id") == ex_id]
    s_ex_on, _ = call("POST", "/api/v1/exercises/%s/enable" % ex_id, admin)
    ok_ex = (s_ex_new == 200 and s_ex_upd == 200 and s_ex_del == 200
             and len(rows) == 1 and rows[0].get("enabled") is False and s_ex_on == 200)
    step("管理员维护动作库", ok_ex,
         "动作 #%s：建/改 → 停用（列表可见停用态）→ 启用" % ex_id)

    # 17. 越权拦截：会员不能改动作库 / 模板
    s_deny_ex, _ = call("POST", "/api/v1/exercises", member, {
        "name": "会员不该建的动作", "muscleGroup": "CORE", "equipment": "BODYWEIGHT", "difficulty": 1,
    })
    s_deny_tpl, _ = call("POST", "/api/v1/templates", member, {
        "name": "会员不该建的模板", "goal": "TONE", "daysPerWeek": 1,
        "items": [{"dayIndex": 1, "orderNo": 1, "exerciseId": exercises[0]["id"],
                   "sets": 3, "reps": 10, "restSec": 60}],
    })
    step("越权拦截", s_deny_ex == 403 and s_deny_tpl == 403,
         "会员建动作 %s / 建模板 %s（期望 403）" % (s_deny_ex, s_deny_tpl))

    # 收尾：放弃本轮生成的计划，保证脚本可以反复跑
    if plan.get("id"):
        call("POST", "/api/v1/plans/%s/abandon" % plan["id"], member)

    passed = sum(1 for _, ok, _ in RESULTS if ok)
    total = len(RESULTS)
    print("\n%d/%d 通过" % (passed, total))
    if passed != total:
        print("失败项：")
        for name, ok, detail in RESULTS:
            if not ok:
                print("  - %s（%s）" % (name, detail))
        return 1
    print("主流程全部走通。")
    return 0


if __name__ == "__main__":
    sys.exit(main())