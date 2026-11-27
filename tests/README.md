# 自动化测试

每个功能一个测试套件，不依赖 JUnit（主项目坚持零第三方依赖），用一个 60 行的迷你断言器实现。

## 运行

```powershell
# 全部（F1–F8）
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\run-tests.ps1

# 只跑某一个
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\run-tests.ps1 -Only F5

# 跑完保留测试库，方便手工查数据
powershell -NoProfile -ExecutionPolicy Bypass -File scripts\run-tests.ps1 -KeepDb
```

脚本会自动：编译主程序 → 编译测试 → 建库 `hq_test` 并导入种子数据 → 逐个套件执行 → 删库。

**不会碰你的演示库 `hospital_queue`。**

## 目录

```
tests/java/com/lwf/hospital/test/
├── TestRunner.java          入口，按 F1/F2… 调度套件
├── Checker.java             断言器（check / eq / expectError）
├── Suite.java               套件接口
├── TestContext.java         包一层 AppContext，另提供直接查库的便捷方法
└── suite/
    ├── F1AuthSuite.java     登录、失败锁定、解锁、禁用账号
    ├── F2OrgSuite.java      科室医生增删改、唯一性、停用联动
    ├── F3ScheduleSuite.java 排班新增、改容量、停诊恢复、加号
    ├── F4RegistrationSuite.java 挂号、排队号、费用、重复与满号
    ├── F5CancelSuite.java   我的挂号筛选、退号与状态守卫
    ├── F6CallSuite.java     叫号、过号、完成、并发叫号
    ├── F7PrioritySuite.java 优先级顺序、同优先级先到先叫
    └── F8ReportSuite.java   报表口径对账、维度、CSV 导出
```

## 写一个新用例

在对应套件的 `execute` 里加一行即可：

```java
c.eq("排队号从 1 开始", 1, view.queueNo());
c.check("候诊队列不为空", !queue.isEmpty());
c.expectError("重复挂号被拒", "已经挂过", () -> service.register(...));
```

期望值优先从数据库现查（`ctx.intOf(...)`），不要写死数字，否则数据一变测试就假红。