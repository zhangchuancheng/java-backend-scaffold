# 后端开发脚手架

基于 Spring Boot、MySQL 和 Redis 的 Java 后端脚手架，支持邮箱验证码注册、密码和验证码登录、JWT 鉴权、令牌刷新及退出登录。项目也包含请求日志功能。

## 本地运行

1. 准备 JDK 17、MySQL、Redis 和 SMTP 服务。MySQL 需要已有 `initproject` 库和项目使用的 `user` 表。
2. 首次克隆时，将 [application.example.yml](src/main/resources/application.example.yml) 复制为同目录的 `application.yml`，填入本机数据库和 SMTP 配置，并按需调整 Redis 地址。
3. 在 IDEA 运行 `InitProjectApplication`，也可以在项目根目录执行 `./mvnw.cmd spring-boot:run`。默认端口是 `8101`。
4. [注册请求示例](src/test/http/user-register.http) 使用邮箱收到的验证码提交注册。

## 更新仓库

在 IDEA 提交修改后推送，也可以在项目根目录执行以下命令。

```powershell
git status
git add -- .
git commit -m "说明本次修改"
git push
```
