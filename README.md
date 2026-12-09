# 门诊挂号系统 · Java 后端

> 基于 **Java 17 + JDBC** 实现的门诊挂号系统后端。项目采用分层架构，业务层通过 `db.DataStore` 接口与数据库解耦，默认提供 MySQL JDBC 实现，控制台菜单作为演示入口。

![Java](https://img.shields.io/badge/Java-17-orange)
![Maven](https://img.shields.io/badge/Maven-3.9%2B-blue)
![MySQL](https://img.shields.io/badge/MySQL-8.x-4479A1)

## 📖 项目简介

系统面向医院门诊挂号场景，支持 **管理员、医生、患者** 三种角色，覆盖科室/医生维护、排班号源、挂号退号、医生叫号和统计报表等核心流程。

项目重点在后端分层设计：

- **界面层**：`Main` 控制台菜单，只负责输入输出和菜单跳转；
- **业务层**：6 个 Service，承担校验、状态流转、排队策略等业务规则；
- **数据访问层**：`db.DataStore` 定义数据库契约，`db.JdbcDataStore` 提供 MySQL 实现；
- **实体层**：User、Dept、Doctor、Schedule、Registration。

数据库表结构由数据库负责同学维护，本仓库不包含建表 SQL、测试代码和演示账号。

## 🛠 技术栈

| 技术 | 说明 |
| ---- | ---- |
| Java 17 | 语言级别，使用 switch 表达式等特性 |
| Maven 3.9+ | 构建工具，IDEA 自带即可 |
| JDBC | 数据访问方式 |
| MySQL 8.x | 默认数据库 |
| MySQL Connector/J 8.4.0 | JDBC 驱动 |

## ✨ 功能特性

1. **登录与角色识别**
   先选择登录身份（管理员/医生/患者），再输入数据库中的账号密码；系统校验账号角色与所选身份是否一致。
2. **科室与医生管理**
   科室新增、修改、查询、启用/停用；医生新增、修改、查询、在职状态调整。
3. **排班与号源管理**
   新增排班、修改排班、调整最大号源、指定星期停诊、按医生查询排班。
4. **患者挂号**
   选科室 → 选医生 → 选就诊日期 → 选号别（急诊/专家/普通）→ 生成排队号。
   挂号时校验科室启用、医生在职、当天出诊、日期不早于今天、号源未满。
5. **我的挂号与退号**
   患者查看本人全部挂号记录；仅“待就诊”记录可退号，退号后释放号源。
6. **医生叫号**
   查看候诊队列、呼叫下一位、标记过号、完成接诊。
7. **优先级排队**
   急诊 > 专家 > 普通；同号别按排队号顺序叫号。
8. **统计报表**
   按日期统计挂号总量与号别分布、挂号状态分布，并按排班计算号源使用率。

## 🏗 系统架构

```text
┌──────────────────────────────┐
│          Main（控制台）       │
└──────────────┬───────────────┘
               │ 调用
┌──────────────▼───────────────┐
│ UserService / DeptService    │
│ ScheduleService              │
│ RegistrationService          │
│ CallService / ReportService  │
└──────────────┬───────────────┘
               │ 只依赖接口
┌──────────────▼───────────────┐
│        db.DataStore          │  ← 数据库访问接口
└──────────────▲───────────────┘
               │ DataStoreFactory 加载
┌──────────────┴───────────────┐
│      db.JdbcDataStore        │  ← MySQL JDBC 实现
└──────────────────────────────┘
```

`DataStoreFactory` 支持两种实现注册方式：

1. `resources/META-INF/services/db.DataStore` 中写入实现类全名（默认已注册 `db.JdbcDataStore`）；
2. 启动参数 `-Dhospital.datastore=实现类全名`，优先级更高。

## 📁 目录结构

```text
Outpatient-Registration-System
├── build.cmd          # 一键构建（自动查找 PATH/IDEA 自带 Maven）
├── run.cmd            # 构建并启动正式版（带 MySQL 驱动）
├── pom.xml            # Maven 配置：Java 17、MySQL 驱动
├── README.md
├── config
│   └── database.properties.example   # 数据库连接配置模板
├── resources
│   └── META-INF
│       └── services
│           └── db.DataStore          # 数据库实现注册文件
└── src
    ├── Main.java      # 程序入口和控制台菜单
    ├── db
    │   ├── DataStore.java            # 数据库访问接口
    │   ├── DataStoreFactory.java     # 实现加载器
    │   ├── DataStoreException.java   # 数据库异常
    │   └── JdbcDataStore.java        # MySQL JDBC 实现
    ├── entity
    │   ├── User.java                 # 用户/角色
    │   ├── Dept.java                 # 科室
    │   ├── Doctor.java               # 医生
    │   ├── Schedule.java             # 排班号源
    │   └── Registration.java         # 挂号/状态/号别
    ├── service
    │   ├── UserService.java          # 登录、角色校验
    │   ├── DeptService.java          # 科室、医生管理
    │   ├── ScheduleService.java      # 排班号源管理
    │   ├── RegistrationService.java  # 挂号、退号
    │   ├── CallService.java          # 叫号、候诊队列
    │   └── ReportService.java        # 统计报表
    └── util
        └── Dates.java                # 日期/星期工具
```

## 🗄 数据库要求

本仓库只保留后端代码、接口和文档；**建表 SQL、测试代码由数据库负责同学维护**。Java 端依赖的表和关键字段如下：

| 表 | 关键字段 | 说明 |
| ---- | ---- | ---- |
| `user_info` | `user_id`、`account`、`password`、`user_name`、`create_time`、`role`、`doc_id` | `role` 取 `ADMIN`/`DOCTOR`/`PATIENT`；医生账号用 `doc_id` 关联医生 |
| `department` | `dept_id`、`dept_name`、`room_id`、`is_enable` | `is_enable`：1 启用，0 停用 |
| `doctor` | `doc_id`、`doc_name`、`doc_level`、`dept_id`、`is_work` | `is_work`：1 在职，0 离职 |
| `schedule` | `schedule_id`、`doc_id`、`monday`~`sunday`、`max_num` | 每位医生一条排班；星期字段 1 出诊、0 休息 |
| `register` | `reg_id`、`user_id`、`dept_id`、`doc_id`、`room_no`、`visit_date`、`reg_time`、`reg_status`、`is_pay`、`reg_type`、`queue_seq`、`queue_no` | 挂号主表，含号别、排队号、状态 |

**挂号状态码**

| 状态码 | 含义 |
| ---- | ---- |
| 1 | 待就诊 |
| 2 | 正在接诊 |
| 3 | 已就诊 |
| 4 | 已取消 |
| 5 | 已过号 |
| 6 | 已过期 |

**号别码**

| 号别码 | 含义 | 排队号前缀 |
| ---- | ---- | ---- |
| 1 | 急诊 | `E` |
| 2 | 专家 | `X` |
| 3 | 普通 | `P` |

> `user_info.role` 与 MySQL 保留字同名，JDBC 实现内部已按标识符方式处理。当前 `JdbcDataStore.authenticate` 按**明文密码**比较；如果数据库存储的是哈希，需要在该方法中适配相应算法。

### 连接配置

复制配置模板并填写实际连接信息：

```powershell
copy config\database.properties.example config\database.properties
```

```properties
url=jdbc:mysql://localhost:3306/guahaodb?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8
user=root
password=你的密码
```

`config/database.properties` 已加入 `.gitignore`，不会被提交。

## 🚀 快速开始

### 环境要求

- JDK 17+
- Maven 3.9+（IDEA 自带即可）
- MySQL 8.x，且数据库同学已完成建表

### 命令行运行

```powershell
.\build.cmd
.\run.cmd
```

- `build.cmd` 默认增量编译；需要彻底清理时执行 `.\build.cmd clean`。
- `run.cmd` 会构建、把 MySQL 驱动复制到 `target/lib`，然后启动 `Main`。
- 如果提示 `mvn` 不是命令，`build.cmd` 会自动查找 IDEA 自带的 Maven。

### IDEA 运行

1. 用 IDEA 打开项目，等待 Maven 自动导入；必要时点击 Maven 面板 **Reload All Maven Projects**；
2. 准备好 `config/database.properties`；
3. 运行 `Main.java` 的 `main` 方法。

> 构建异常时先执行 **Build → Rebuild Project**；仍提示找不到 `entity` 包或 `Main` 类时，可执行 **File → Invalidate Caches** 后重启 IDEA。

## 🔌 后端接口

业务层只依赖 [`db.DataStore`](src/db/DataStore.java)，不直接依赖 JDBC。默认实现在 [`db.JdbcDataStore`](src/db/JdbcDataStore.java)，已注册到 [`resources/META-INF/services/db.DataStore`](resources/META-INF/services/db.DataStore)。

### 接口约定

- 查询方法返回非 null 列表；单条查询不到返回 `null`；
- `insertXxx` 必须回填数据库生成的主键并返回实体；
- `updateXxx` 返回是否至少更新一行；
- `authenticate` 负责密码校验，账号比较忽略首尾空格和大小写；
- 日期按“天”比较，忽略时分秒；
- 底层异常统一包装为 `DataStoreException`。

### 方法分组

| 分组 | 方法 |
| ---- | ---- |
| 用户 | `findAllUsers()`、`findUserById(id)`、`authenticate(account, password)` |
| 科室 | `findAllDepts()`、`findDeptById(id)`、`insertDept(dept)`、`updateDept(dept)` |
| 医生 | `findAllDoctors()`、`findDoctorById(id)`、`findDoctorsByDeptId(deptId)`、`insertDoctor(doctor)`、`updateDoctor(doctor)` |
| 排班 | `findAllSchedules()`、`findScheduleById(id)`、`findScheduleByDocId(docId)`、`insertSchedule(schedule)`、`updateSchedule(schedule)` |
| 挂号 | `findAllRegistrations()`、`findRegistrationById(id)`、`findRegistrationsByUser(userId)`、`findRegistrationsByDoctor(docId)`、`insertRegistration(reg)`、`updateRegistration(reg)` |

### 替换实现

如果数据库同学使用 MyBatis 或其他数据库，只需新增实现类：

```java
public class MyDataStore implements db.DataStore {
    public MyDataStore() {
        // 初始化连接池/数据源
    }
    // 实现 DataStore 的全部方法
}
```

然后任选一种方式注册：

- 修改 `resources/META-INF/services/db.DataStore`，写入 `MyDataStore` 的全类名；
- 或启动时加 `-Dhospital.datastore=com.example.MyDataStore`。

业务层和界面层无需修改。

### 在业务代码中使用

```java
DataStore dataStore = DataStoreFactory.create();
UserService userService = new UserService(dataStore);
```

`DataStoreFactory` 在找不到实现时会返回 `null`，`Main` 会输出接入提示。

## 👥 角色与权限

| 角色 | 权限 |
| ---- | ---- |
| 管理员 | 科室管理、医生管理、排班维护、查看挂号统计报表 |
| 医生 | 查看候诊队列、叫号、标记过号、完成接诊 |
| 患者 | 发起挂号、查询个人挂号记录、退号 |

登录页通过数字选择身份：`1` 管理员、`2` 医生、`3` 患者、`0` 退出。账号、密码和角色以数据库数据为准。

## 📌 核心业务规则

- **号源容量**：按医生、就诊日期统计有效挂号数量，达到排班 `max_num` 后拒绝挂号；退号释放号源。
- **出诊校验**：就诊日期的星期字段必须为 1；停诊设置为 0 后不能挂号。
- **排队号**：按“医生 + 日期 + 号别”生成，格式为 `E001` / `X001` / `P001`。
- **叫号顺序**：急诊 > 专家 > 普通，同号别按 `queue_seq` 升序。
- **退号限制**：只能退本人、状态为“待就诊”的记录；已叫号、已接诊、已过号不可退。
- **角色校验**：账号实际角色必须与登录页所选身份一致，否则拒绝登录。

## ⚠️ 常见问题

| 现象 | 处理方式 |
| ---- | ---- |
| `缺少数据库配置项 url` | 复制 `config/database.properties.example` 为 `config/database.properties` 并填写 |
| `Unknown database` | 数据库还没建好，请联系数据库负责同学 |
| `Access denied` | 检查配置文件里的用户名/密码 |
| `Public Key Retrieval is not allowed` | MySQL 8 的 `caching_sha2_password` 认证需要连接串加 `allowPublicKeyRetrieval=true`（示例配置已包含） |
| `表结构不完整` | 数据库缺少角色、号别、排队号等字段，请数据库同学补齐 |
| `未找到数据库实现` | `resources/META-INF/services/db.DataStore` 为空或实现类未注册 |
| `mvn` 不是命令 | 使用 `.\build.cmd`，它会查找 IDEA 自带的 Maven |
| IDEA 报找不到 `entity`/`Main` | Maven Reload 后执行 **Build → Rebuild Project** |

## 📦 仓库范围与分支

本仓库只包含后端代码、数据库接口和文档：

- 不包含建表/升级 SQL（由数据库负责同学维护）；
- 不包含测试代码和演示数据；
- 不包含数据库密码等本地配置。

分支说明：

- `dev`：当前开发分支；
- `main`：稳定版本分支。

## 💡 后续扩展

- 将 `JdbcDataStore` 替换为 MyBatis 或连接池实现；
- 增加日志、参数校验和统一异常处理；
- 管理员为新增医生创建登录账号；
- 增加 Web / Swing 前端。
