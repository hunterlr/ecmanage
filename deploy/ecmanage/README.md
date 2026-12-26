# ecmanage 部署说明（Docker）

> 服务器环境：Ubuntu 18.04、Docker 24 + Compose v2
> 首次部署：2026-12-25
> 访问地址：`http://<服务器IP>:<对外端口>`，对外端口在 `.env` 的 `WEB_PORT` 里设置

## 1. 访问方式

系统以「IP 或域名 + 对外端口」、HTTP 的方式提供访问，不经过服务器上已有的入口 nginx，也不使用 80 和 443 端口。

选择这种方式的原因：机房的网络只放行登记过的域名，未登记的域名在 80 和 443 端口上无法访问，也因此无法申请 HTTPS 证书。本系统是内部使用，所以改为带端口访问。

**注意**：HTTP 不加密，登录时输入的账号密码在网络上是以明文传输的。请只在内网或可信网络里使用，不要在公共 Wi-Fi 下登录。

## 2. 部署结构

服务器上没有直接安装 Java、MySQL、nginx，所有服务都运行在 Docker 里，本系统沿用同样的方式。

| 容器 | 镜像 | 作用 | 对外端口 |
|---|---|---|---|
| `ecmanage-mysql` | `mysql:8.0` | 数据库，数据保存在 `mysql/data` | 无 |
| `ecmanage-backend` | `eclipse-temurin:8-jre` + 后端程序 | Spring Boot，端口 8080 | 无 |
| `ecmanage-web` | `nginx:alpine` | 提供后台页面，并把 `/api/` 转给后端 | `WEB_PORT`，由你在 `.env` 里指定 |

三个容器都在内部网络 `ecmanage_internal` 里，后端和数据库不对公网开放端口。

服务器上的目录：

```
/www/dockerfile/ecmanage
├── docker-compose.yml
├── .env                      数据库密码，权限 600，不进代码仓库
├── backend/
│   ├── Dockerfile
│   ├── lingxiao.jar
│   ├── config/application-prod.yml
│   ├── data/upload/          上传的文件
│   └── logs/                 后端日志
├── web/
│   ├── default.conf
│   └── html/                 后台页面（lx-ui-admin/dist）
├── nginx/                    备用：以后改用 80 / 443 端口时的入口 nginx 配置
└── bin/renew-cert.sh         备用：以后改用 HTTPS 时申请和续期证书
```

## 3. 文件对应关系

| 服务器上的文件 | 来源（本仓库） |
|---|---|
| `docker-compose.yml` | `deploy/ecmanage/docker-compose.yml` |
| `backend/Dockerfile` | `deploy/ecmanage/backend/Dockerfile` |
| `backend/lingxiao.jar` | `mvn -DskipTests package` 生成的 `lx-boot/target/lingxiao.jar` |
| `backend/config/application-prod.yml` | `deploy/ecmanage/config/application-prod.yml` |
| `web/default.conf` | `deploy/ecmanage/web/default.conf` |
| `web/html/` | `lx-ui-admin` 执行 `npm run build` 生成的 `dist/` |

## 4. 首次部署步骤

1. **准备文件**：本地构建后端和前端，按第 3 节上传到 `/www/dockerfile/ecmanage/`。
2. **生成密码文件**：复制 `.env.example` 为 `.env`，填入两个随机密码和对外访问端口 `WEB_PORT`，执行 `chmod 600 .env`。
3. **启动**：

   ```bash
   cd /www/dockerfile/ecmanage
   docker compose up -d
   docker compose ps
   docker logs -f ecmanage-backend     # 看到 Started LingxiaoApplication 即成功
   ```

   数据表由后端自动创建。后端容器启动时会读取 `config/application-prod.yml`。
4. **验证**：浏览器打开 `http://服务器IP:WEB_PORT`，登录后修改 admin 密码，并逐个检查六个页面。

## 5. 修改访问端口

编辑服务器上的 `.env` 文件，修改 `WEB_PORT` 的值，然后执行：

```bash
cd /www/dockerfile/ecmanage
docker compose up -d
```

`docker-compose.yml` 里不需要改动，对外端口只由 `.env` 控制。新端口需要没有被服务器上的其他服务占用。

## 6. 日常运维

```bash
cd /www/dockerfile/ecmanage

docker compose ps                      # 状态
docker compose logs -f --tail 200 backend
docker compose restart backend         # 重启后端
docker compose down                    # 停止（数据保留在挂载目录里）
docker compose up -d                   # 启动
```

**升级后端**：替换 `backend/lingxiao.jar`，执行 `docker compose up -d --build backend`。

**升级前端**：替换 `web/html/` 下的文件，执行 `docker exec ecmanage-web nginx -s reload`。

**备份**：需要备份两处，`mysql/data/` 和 `backend/data/upload/`。

## 7. 生产配置与开发环境的区别

| 配置 | 生产环境的值 |
|---|---|
| 数据库 | 地址 `mysql`，库名 `ecmanage`，账号 `ecmanage`，密码来自 `.env` |
| 电商模块 | 开启 |
| 内容管理、会员、工作流、代码生成器、演示模块 | 关闭 |
| 接口文档 | 关闭，后端的 `/doc.html` 和 `/v3/api-docs` 返回 404 |
| SQL 调试日志 | 不打印 |
| 登录验证码 | 开启 |
| 上传文件 | 保存在 `backend/data/upload/` |
| 会话存储 | 保存在后端内存里，重启后端后需要重新登录 |

## 8. 与服务器上其他服务的关系

- 服务器上已有其他网站在运行，它们使用 80 和 443 端口。本系统不使用这两个端口，也没有修改它们的配置。
- `WEB_PORT` 指定的端口不能与服务器上其他服务正在使用的端口冲突。
- `docker compose pull` 会更新服务器上 `nginx:alpine` 这个标签指向的镜像版本。服务器上其他正在运行的 nginx 容器不受影响，它们重建时才会用到新版本。

## 9. 以后改用标准的 HTTPS 访问

`nginx/` 和 `bin/renew-cert.sh` 是为此准备的备用文件，其中的域名是示例域名 `ecmanage.example.com`，使用前需要替换成你自己的域名。前提是机房已经放行该域名，然后按下面的顺序操作：

1. 把 `nginx/erp.http.conf` 的内容追加到 `/www/docker/docker-compose/nginx/vhost.conf`，先备份原文件，再执行 `docker exec crmeb_nginx nginx -t` 和 `docker exec crmeb_nginx nginx -s reload`。
2. 执行 `./bin/renew-cert.sh --init 邮箱地址` 申请证书。
3. 把 `nginx/erp.https.conf` 的内容追加到同一个文件，再检查并重新加载。
4. 新建 `/etc/cron.d/ecmanage-cert`，内容为
   `0 3,15 * * * root /www/dockerfile/ecmanage/bin/renew-cert.sh >> /www/dockerfile/ecmanage/logs/cert-renew.log 2>&1`，用于自动续期。
5. 在 `.env` 里删掉 `WEB_PORT`（或在 `docker-compose.yml` 里去掉 `web` 的 `ports`），并给 `web` 加上入口 nginx 所在的网络（external）。

这几步还没有在服务器上实际验证过。
