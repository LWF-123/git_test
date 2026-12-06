# 门诊挂号系统｜Java控制台课程设计项目
> 基于 Java 实现的控制台门诊挂号管理系统，数据库访问通过 `db.DataStore` 接口对接。
> 实现三种角色权限：管理员、医生、患者，共8项核心业务功能。

## ✨ 功能列表
1. **登录与角色识别（管理员 / 医生 / 患者）**
   登录页先选择登录身份（管理员/医生/患者），再输入数据库中的账号和密码；系统会校验账号角色是否与所选身份一致，然后进入对应操作菜单。医生账号通过 `docId` 关联医生档案。
2. **科室与医生信息管理**
    - 科室：新增、修改、查询、启用/停用科室
    - 医生：新增、修改、查询、修改在职状态
3. **排班（号源）管理**
   新增排班、修改排班信息、修改号源容量（加号）、指定星期停诊、查询排班
4. **患者挂号**
   流程：选科室 → 选择医生 → 选择就诊日期 → 选择号别（急诊/专家/普通）→ 自动生成排队号
   挂号时校验：科室启用、医生在职、医生当天出诊、日期不早于今天、号源未满
5. **我的挂号查询 & 退号**
   查看个人全部挂号记录；仅本人“待就诊”记录支持退号，退号后状态变更为已取消并释放号源
6. **医生叫号模块**
   查看候诊队列、呼叫下一位患者、标记患者过号、标记接诊完成
7. **优先级排队策略**
   急诊 > 专家 > 普通；同号别按照排队号先后顺序排队
8. **号源与挂号量统计报表（管理员）**
   按日期统计有效挂号总量与各类型挂号数量；挂号状态分布统计；按真实排班计算号源使用率

> 系统不内置演示数据：账号、科室、医生、排班和挂号记录均来自数据库实现。

## 📁 项目目录结构
```
Outpatient-Registration-System
├── .gitignore        # Git 忽略配置，过滤 IDEA、编译垃圾文件
├── build.cmd         # 一键构建脚本（优先用 PATH/IDEA 自带的 Maven）
├── run.cmd           # 编译并启动正式版（连接 MySQL）
├── run-demo.cmd      # 本地演示启动（自动编译 test/TestDataStore）
├── pom.xml           # Maven 构建配置（源码目录为 src，Java 17，含 MySQL 驱动）
├── README.md         # 项目说明文档
├── config
│   └── database.properties.example   # 数据库连接配置模板（复制为 database.properties 使用）
├── resources
│   └── META-INF
│       └── services
│           └── db.DataStore        # 数据库实现类注册文件（默认注册 db.JdbcDataStore）
├── sql
│   ├── init-guahaodb.sql           # 全新数据库：建库建表 + 演示数据（已修正建表顺序）
│   └── upgrade-for-java.sql        # 已有 guahaodb：补字段 + 演示账号
├── test
│   └── TestDataStore.java          # 仅本地演示/测试用的内存实现
└── src
    ├── Main.java     # 程序入口，控制台菜单交互
    ├── db
    │   ├── DataStore.java          # 数据库访问接口
    │   ├── DataStoreFactory.java   # 数据库实现类加载器
    │   ├── DataStoreException.java # 数据库访问异常
    │   └── JdbcDataStore.java      # MySQL JDBC 实现
    ├── entity        # 实体类包
    │   ├── Dept.java               # 科室实体
    │   ├── Doctor.java             # 医生实体
    │   ├── Registration.java       # 挂号实体，包含挂号状态、号别枚举
    │   ├── Schedule.java           # 排班号源实体
    │   └── User.java               # 用户实体（管理员、医生、患者）
    ├── service       # 业务逻辑层
    │   ├── CallService.java        # 医生叫号、候诊队列业务
    │   ├── DeptService.java        # 科室、医生信息管理业务
    │   ├── RegistrationService.java # 挂号、退号业务
    │   ├── ReportService.java      # 挂号统计报表业务
    │   ├── ScheduleService.java    # 排班、号源管理业务
    │   └── UserService.java        # 用户登录、角色校验
    └── util
        └── Dates.java              # 日期解析、格式化、星期换算
```

## 🗄️ 数据库准备

项目默认使用 [`db.JdbcDataStore`](src/db/JdbcDataStore.java) 连接 MySQL：

1. 初始化数据库，二选一：
   - **已有 `guahaodb` 表**：执行 [`sql/upgrade-for-java.sql`](sql/upgrade-for-java.sql)，补角色、医生关联、号别、排队号字段和账号；
   - **全新数据库**：执行 [`sql/init-guahaodb.sql`](sql/init-guahaodb.sql)，它会建库建表并写入科室/医生/排班/账号演示数据（已修正原脚本中 `register` 在 `user_info` 之前导致的外键问题）。
2. 复制 [`config/database.properties.example`](config/database.properties.example) 为 `config/database.properties`，填写实际的 `url`、`user`、`password`。
   - `config/database.properties` 已加入 `.gitignore`，不会被提交。
3. 确认 MySQL 服务已启动（本机默认端口 `3306`）。

> 说明：`user_info` 的 `role` 是 MySQL 保留字，脚本和 Java 代码里都使用了反引号。原脚本的 `register` 表在 `user_info` 之前创建，全新执行会因外键失败；请使用 `init-guahaodb.sql` 或在建表时把 `user_info` 放到 `register` 前面。
>
> 如果之前执行原脚本只建出了部分表，先执行 `DROP DATABASE guahaodb;` 再运行 `init-guahaodb.sql`（会清空旧数据）；已经有完整数据不要这么做，改用 `upgrade-for-java.sql`。

升级脚本会写入以下演示账号（角色选择分别为 1 管理员、2 医生、3 患者）：

| 身份 | 账号 | 密码 |
| ---- | ---- | ---- |
| 管理员 | `admin` | `admin123` |
| 医生 | `doctor1` ~ `doctor20`（按 doctor 表生成） | `123456` |
| 患者 | `patient1`、`patient2`、`patient3` | `123456` |

## 🚀 项目运行说明
1. 开发环境：IDEA + JDK17+（Maven 使用 IDEA 自带的即可）
2. 用 IDEA 打开项目，等待 Maven 自动导入完成；若没有自动导入，打开右侧 Maven 面板点一下 **Reload All Maven Projects**
3. 按上面“数据库准备”执行升级 SQL，并创建 `config/database.properties`
4. 运行 `Main.java` 的 main 主方法，登录页先选择身份，再输入账号和密码

> 没有配置数据库时，`Main` 会提示“数据库初始化失败：缺少数据库配置项 url...”；配置好连接信息后即可正常登录。

## 🧪 本地演示（不接数据库）
不想连数据库时，可以先用 `test/TestDataStore.java` 的临时实现体验完整菜单：

```powershell
.\run-demo.cmd
```

- `run-demo.cmd` 会通过 `-Dhospital.datastore=TestDataStore` 覆盖默认的 `db.JdbcDataStore`；
- 只用于本地演示，`src` 正式代码里没有内存数据库；
- 演示账号：`admin/admin123`、`doctor1~3/123456`、`patient1~3/123456`；
- 接入真实数据库后，删除 `test/TestDataStore.java` 和 `run-demo.cmd` 即可。

也可以在项目根目录直接执行一键构建并启动正式版（连接 MySQL）：

```powershell
.\run.cmd
```

`run.cmd` 会调用 `build.cmd`，Maven 会把 MySQL 驱动复制到 `target/lib`，然后带着依赖启动 `Main`。

只构建不启动：

```powershell
.\build.cmd
java -cp "target/classes;target/lib/*" Main
```

`.\build.cmd` 默认只做增量编译，不会删除 `target/classes`；需要彻底清理时执行 `.\build.cmd clean`。

> 如果命令行提示 `mvn` 不是命令，说明 Maven 没加入 PATH；`build.cmd` 会自动查找 IDEA 自带的 Maven。也可以在 IDEA 右侧 Maven 面板执行 compile。

> 构建/运行异常时：先点 Maven 面板 **Reload All Maven Projects**，再执行 **Build → Rebuild Project**。若仍提示找不到 `entity` 包或 `Main` 类，执行 **File → Invalidate Caches** 后重启 IDEA；命令行 `.\build.cmd` 可以验证源码本身是否正常。

## 🔌 数据库接口对接
默认实现是 [`db.JdbcDataStore`](src/db/JdbcDataStore.java)（MySQL），已经注册到 [`resources/META-INF/services/db.DataStore`](resources/META-INF/services/db.DataStore)。业务层和界面层只依赖 [`db.DataStore`](src/db/DataStore.java) 接口，不直接写 SQL。

如果数据库同学要换成 MyBatis 或其他数据库实现，按以下方式替换：

1. 新建实现类，例如 `com.example.jdbc.MyDataStore implements db.DataStore`；
2. 提供公共无参构造方法，在构造方法或首次使用时建立数据库连接；
3. 用 JDBC / MyBatis 实现接口中的全部方法；
4. 注册实现类，任选一种方式：
   - 在 [`resources/META-INF/services/db.DataStore`](resources/META-INF/services/db.DataStore) 中写入实现类全名（推荐，IDEA 直接运行即可）；
   - 启动参数加 `-Dhospital.datastore=com.example.jdbc.MyDataStore`。

接口约定：
- 查询方法返回非 null 列表，单条查不到返回 `null`；
- `insertXxx` 必须把数据库生成的主键回填到实体并返回该实体；
- `updateXxx` 返回是否至少更新了一行；
- `authenticate` 负责按数据库中的密码格式校验（明文或哈希由实现方决定），账号比较忽略首尾空格和大小写；
- 排班按“每位医生一条记录”使用；日期字段按“天”比较；
- 底层 `SQLException` 请包装成 `DataStoreException` 抛出。

接口方法分组：

| 分组 | 方法 |
| ---- | ---- |
| 用户 | `findAllUsers()`、`findUserById(id)`、`authenticate(account, password)` |
| 科室 | `findAllDepts()`、`findDeptById(id)`、`insertDept(dept)`、`updateDept(dept)` |
| 医生 | `findAllDoctors()`、`findDoctorById(id)`、`findDoctorsByDeptId(deptId)`、`insertDoctor(doctor)`、`updateDoctor(doctor)` |
| 排班 | `findAllSchedules()`、`findScheduleById(id)`、`findScheduleByDocId(docId)`、`insertSchedule(schedule)`、`updateSchedule(schedule)` |
| 挂号 | `findAllRegistrations()`、`findRegistrationById(id)`、`findRegistrationsByUser(userId)`、`findRegistrationsByDoctor(docId)`、`insertRegistration(reg)`、`updateRegistration(reg)` |

> 默认注册的是 `db.JdbcDataStore`；如果没有创建 `config/database.properties`，`Main` 会提示数据库配置缺失。只有把注册文件清空时，才会打印“未找到数据库实现”的接入说明。

> MySQL 驱动 `mysql-connector-j` 已加入 `pom.xml`，无需额外下载配置。

## 🔑 登录账号
账号来自数据库的用户表（例如 `user_info`）：登录页选择身份后输入账号，密码由 `DataStore.authenticate()` 校验；账号角色必须与所选身份一致。账号密码以数据库中的实际数据为准。

> 登录时先选择身份（管理员/医生/患者），再输入账号和密码；账号不存在、密码错误或角色不匹配都会提示重新登录。

## ⚠️ 数据说明
- 所有数据由 `DataStore` 实现持久化到数据库，程序本身不保存数据。
- 挂号成功后会生成排队号（急诊 `E001`、专家 `X001`、普通 `P001`），同一医生、同一天、同号别递增。
- 退号只允许本人“待就诊”记录；已叫号、已接诊、已过号的记录不能退号。

## 👥 角色权限
| 角色 | 权限 |
| ---- | ---- |
| 管理员 | 科室管理、医生管理、排班维护、查看挂号统计报表 |
| 医生 | 查看候诊队列、叫号、标记过号、完成接诊 |
| 患者 | 发起挂号、查询个人挂号记录、退号 |

## 📌 Git分支说明
- `dev`：开发分支，当前工作分支，包含完整实现
- `master`：主分支，保存初始骨架版本

## 📝 开发日志
1. 搭建项目包结构，创建.gitignore
2. 编写实体类：User、Dept、Doctor、Schedule、Registration
3. 用户登录与角色识别
4. 科室与医生信息管理
5. 排班号源管理（新增、修改、加号、停诊）
6. 患者挂号、挂号查询、退号功能
7. 医生叫号 + 候诊队列优先级排序
8. 管理员统计报表模块
9. 编写项目README文档
10. 补全全部 Service 业务实现，修复登录、日期、列表展示、非法输入、医生身份映射、挂号校验等缺陷
11. 移除内存演示数据，新增 `db.DataStore` 数据库接口与实现加载器，业务层改为依赖接口
12. 新增 MySQL `db.JdbcDataStore`、数据库升级 SQL、连接配置模板和演示账号

## 💡 扩展方向（后续可以继续开发）
- 将 `db.JdbcDataStore` 替换为 MyBatis 或连接池实现
- 增加日志记录
- 管理员为新增医生创建登录账号
- 前端页面（Swing / Web）
