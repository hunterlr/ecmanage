#!/bin/bash
# =====================================================================
# ecmanage · Let's Encrypt 证书申请与自动续期
# ---------------------------------------------------------------------
# 在服务器上以 root 运行：
#   首次申请：  ./renew-cert.sh --init 邮箱地址
#   手动续期：  ./renew-cert.sh
#   自动续期：  已写入 /etc/cron.d/ecmanage-cert，每天运行两次；证书未到续期期不会重复申请
#
# 原理：用 certbot 官方镜像做 webroot 验证。验证文件写到入口 nginx 容器的
# /var/www（对应宿主机 /www/docker/crmeb）。申请或续期成功后，把证书复制到
# 入口 nginx 能读到的位置，并重新加载 nginx。
# =====================================================================
set -euo pipefail

DOMAIN="ecmanage.example.com"
EMAIL="${EC_CERT_EMAIL:-}"
ACME_DIR="/www/docker/crmeb/.well-known"
LETSENCRYPT_DIR="/etc/letsencrypt"
CERT_DIR="/www/docker/crmeb/ssl/${DOMAIN}"
ENTRY_NGINX="crmeb_nginx"

if [ "${1:-}" = "--init" ]; then
  shift
  EMAIL="${1:?首次申请需要提供邮箱，例如：./renew-cert.sh --init you@example.com}"
fi

mkdir -p "$ACME_DIR/acme-challenge" "$CERT_DIR"

CERTBOT_ARGS=(--rm
  -v "$LETSENCRYPT_DIR:$LETSENCRYPT_DIR"
  -v /www/docker/crmeb:/var/www
  certbot/certbot certonly
  --webroot -w /var/www
  -d "$DOMAIN"
  --non-interactive --agree-tos
  --keep-until-expiring)

if [ -n "$EMAIL" ]; then
  CERTBOT_ARGS+=(-m "$EMAIL")
fi

docker run "${CERTBOT_ARGS[@]}"

# 把证书放到入口 nginx 容器能读取的位置（它只挂载了 /www/docker/crmeb）
install -m 644 "$LETSENCRYPT_DIR/live/$DOMAIN/fullchain.pem" "$CERT_DIR/fullchain.pem"
install -m 600 "$LETSENCRYPT_DIR/live/$DOMAIN/privkey.pem" "$CERT_DIR/privkey.pem"

# 重新加载入口 nginx；失败时保留原配置并报错
if docker exec "$ENTRY_NGINX" nginx -t; then
  docker exec "$ENTRY_NGINX" nginx -s reload
  echo "证书已更新，入口 nginx 已重新加载。"
else
  echo "入口 nginx 配置检查未通过，没有重新加载。请检查后手动执行：docker exec $ENTRY_NGINX nginx -t" >&2
  exit 1
fi
