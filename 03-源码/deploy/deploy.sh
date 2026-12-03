#!/usr/bin/env bash
# FitMate 部署脚本（在服务器上执行，由 push.ps1 或手工调用）
#
# 前置：application 的 jar 与前端 dist 已上传到 /tmp/fitmate-release/
#   app.jar     -> /opt/fitmate/app.jar
#   web/        -> /opt/fitmate/web/
#
# 做四件事：备份旧 jar → 替换文件 → 重启服务 → 探活；失败自动回滚。
set -euo pipefail

APP_DIR=/opt/fitmate
RELEASE_DIR=${RELEASE_DIR:-/tmp/fitmate-release}
STAMP=$(date +%Y%m%d-%H%M%S)
BACKUP_DIR="$APP_DIR/backup/$STAMP"
SERVICE=fitmate-backend

say() { printf '\n[%s] %s\n' "$(date +%H:%M:%S)" "$1"; }
fail() { printf '\n[ERROR] %s\n' "$1" >&2; exit 1; }

[[ -f "$RELEASE_DIR/app.jar" ]] || fail "缺少 $RELEASE_DIR/app.jar"
[[ -d "$RELEASE_DIR/web" ]]    || fail "缺少 $RELEASE_DIR/web/"

say "1/5 备份当前版本到 $BACKUP_DIR"
mkdir -p "$BACKUP_DIR"
[[ -f "$APP_DIR/app.jar" ]] && cp "$APP_DIR/app.jar" "$BACKUP_DIR/app.jar"
[[ -d "$APP_DIR/web" ]] && cp -a "$APP_DIR/web" "$BACKUP_DIR/web"
# 只保留最近 3 份备份，避免磁盘被撑满
ls -1dt "$APP_DIR"/backup/*/ 2>/dev/null | tail -n +4 | xargs -r rm -rf

say "2/5 替换后端 jar"
install -m 644 "$RELEASE_DIR/app.jar" "$APP_DIR/app.jar.new"
mv "$APP_DIR/app.jar.new" "$APP_DIR/app.jar"

say "3/5 替换前端静态文件"
rm -rf "$APP_DIR/web.new" && mkdir -p "$APP_DIR/web.new"
cp -a "$RELEASE_DIR/web/." "$APP_DIR/web.new/"
rm -rf "$APP_DIR/web" && mv "$APP_DIR/web.new" "$APP_DIR/web"

say "4/5 重启服务"
systemctl restart "$SERVICE"

say "5/5 探活（最多 60 秒）"
for i in $(seq 1 60); do
    if curl -fsS -m 2 http://127.0.0.1:8080/api/v1/health >/dev/null 2>&1; then
        say "健康检查通过（${i}s）"
        curl -s -m 2 http://127.0.0.1:8080/api/v1/health
        printf '\n\n部署成功。版本备份：%s\n' "$BACKUP_DIR"
        exit 0
    fi
    sleep 1
done

say "探活失败，开始回滚"
systemctl stop "$SERVICE" || true
[[ -f "$BACKUP_DIR/app.jar" ]] && cp "$BACKUP_DIR/app.jar" "$APP_DIR/app.jar"
rm -rf "$APP_DIR/web" && cp -a "$BACKUP_DIR/web" "$APP_DIR/web"
systemctl start "$SERVICE"
fail "部署失败，已回滚到 $STAMP 之前的版本。排查：journalctl -u $SERVICE -n 100 --no-pager"