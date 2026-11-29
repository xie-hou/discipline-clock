# 强制自律时钟 (DisciplineClock)

一款专为安卓手机设计的**单次连续时长强制自律工具（Demo）**。

## 核心功能

- **悬浮自律时钟**：打开受控应用时自动浮出可拖拽胶囊计时器，实时显示本次剩余时长，快到点自动变色预警。
- **单次时长强制锁屏**：达到单次连续使用上限后，立即弹出全屏锁定拦截页（禁用返回键）并进入冷却倒计时。
- **「求求你让我继续看」魔性求饶解锁**：
  - 连点求饶按钮，文案随进度五段动态变化，每次点击带短震动反馈，每 20 下按钮轻微躲避防止闭眼连点。
  - 点满目标次数立刻解除当前锁屏并**解放 10 分钟**重新计时。
  - 支持「当天越求越难」递增门槛，并在首页记录今日锁定与求饶战绩。
- **便捷规则与权限引导**：支持一键体验锁定效果、已安装应用搜索勾选、15 秒快速测试预设，以及无障碍/悬浮窗/通知/电池优化权限自检。

## 技术栈

- Android 原生 **Kotlin 2.0** + **Jetpack Compose (Material 3)**
- `AccessibilityService`（前台应用监听） + `WindowManager`（悬浮窗时钟） + `ForegroundService`（后台保活）
- `minSdk = 26` / `compileSdk = 34`

## 本地构建

在配置好 JDK 17/21 与 Android SDK（Platform 34 + Build Tools 34.0.0）后，执行：

```bash
gradle assembleDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。
