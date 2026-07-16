# KuiklyMap

适配 Kuikly 框架的跨平台腾讯地图组件，支持 Android / iOS / 鸿蒙三端。

## 功能特性

- **地图显示**：标准腾讯地图底图展示，支持 2D / 3D 楼块、POI 标注、实时路况等图层控制
- **相机控制**：支持设置地图中心点、缩放级别，以及 `moveCamera` 动画移动
- **定位蓝点**：内置定位蓝点显示，支持跟随模式（`followUserLocation`）与自由模式，Android 端集成 `LocationSource` 驱动蓝点位置与朝向更新
- **手势交互**：支持拖动、缩放、旋转、倾斜手势的细粒度开关控制，以及一键关闭所有手势
- **地图事件**：提供 `mapReady`、`mapLoaded`、`mapClick`、`mapLongClick`、`mapPoiClick`、`cameraChange`、`cameraChangeFinished` 等完整事件回调
- **多平台适配**：对齐三端原生地图 SDK 差异，Kuikly 侧统一 `TencentMapView` 组件，`setProp` / `call` 驱动原生视图

## 架构设计

采用**自定义 View** 模式，而非 Module 模式。KMP 层通过 `DeclarativeBaseView<TencentMapAttr, TencentMapEvent>` 定义统一组件，通过 `setProp`（属性）和 `call`（方法）与各端原生 MapView 通信。

> 与定位 SDK（`KuiklyLocation`）的差异：地图 SDK 采用 View 组件而非 Module，因为地图本质是 UI 视图，需要占据页面布局空间。定位 SDK 是纯逻辑层能力，因此走 Module 方式。

| 平台 | 原生地图 API | 原生定位 API |
|------|------------|------------|
| Android | `com.tencent.tencentmap.mapsdk.maps.TencentMap` / `TextureMapView` | `TencentLocationManager`（蓝点位置驱动） |
| iOS | `QMapKit.QMapView` | QMapKit 内置 `showsUserLocation` + `QUserTrackingMode` |
| 鸿蒙 | `@tencentmap/map` MapComponent / MapController | `@tencentmap/location_sdk` TencentLocationManager（蓝点位置驱动） |

## 项目结构

```text
KuiklyMap/
├── KuiklyMap/                            # KMP 公共模块：Kuikly 侧组件定义 / 数据模型
│   └── src/commonMain/kotlin/com/tencent/kuiklybase/location/
│       └── TencentMapView.kt             # DeclarativeBaseView 组件 + attr/event/data classes
├── KuiklyMapAndroid/                     # Android 原生实现
│   └── src/main/java/com/tencent/kuiklybase/location/android/
│       └── KRTencentMapView.kt           # IKuiklyRenderViewExport 实现，TextureMapView + LocationSource
├── KuiklyMapIOS/                         # iOS 原生实现
│   ├── KRMapView.h
│   └── KRMapView.m                       # KuiklyRenderViewExportProtocol 实现，QMapView + QMapViewDelegate
├── KuiklyMapOhos/                        # HarmonyOS 原生实现
│   └── src/main/ets/
│       └── KRMapView.ets                 # KuiklyRenderBaseView 实现，MapController + TencentLocationManager
├── KuiklyMapIOS.podspec
├── publish-maven.sh
└── README.md
```

## 接入指南

**仓库配置**
```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        maven("https://mirrors.tencent.com/nexus/repository/maven-tencent/")
    }
}
```

### 1. KMP 层（DSL 侧）

```kotlin
// build.gradle.kts
dependencies {
    implementation("com.tencent.kuiklybase:KuiklyMap:0.0.2-2.1.21")
}
```

### 2. Android 端

```kotlin
// build.gradle.kts
dependencies {
    implementation("com.tencent.kuiklybase:KuiklyMapAndroid:0.0.2-2.1.21")
}
```

**配置腾讯地图 Key：**

> 开发者必须到[腾讯地图官网](https://lbs.qq.com/)申请开发者 Key，才能正常使用 SDK 功能。Key 输入位置**统一在 `AndroidManifest.xml`**，其他地方输入无效。

**方式一（推荐）：通过 `local.properties` 管理 Key，避免泄露到版本控制**

1. 在项目根目录的 `local.properties` 中添加：
```properties
mapsdk.key=YOUR_TENCENT_MAP_KEY
```

2. 在宿主 `build.gradle.kts` 中配置 `manifestPlaceholders`：
```kotlin
val localProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) {
        localFile.inputStream().use { load(it) }
    }
}
val tencentMapSdkKey = localProperties.getProperty("mapsdk.key", "")

android {
    defaultConfig {
        manifestPlaceholders["TencentMapSDK_KEY"] = tencentMapSdkKey
    }
}
```

**方式二：直接在 `AndroidManifest.xml` 中硬编码（不推荐，容易泄露到版本控制）**

**AndroidManifest.xml 声明权限和 Key：**
```xml
<!-- 权限 -->
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

<!-- 腾讯地图 Key（必须放 <application> 内） -->
<meta-data
    android:name="TencentMapSDK"
    android:value="${TencentMapSDK_KEY}" />   <!-- 方式一：通过 manifestPlaceholders 注入 -->
    <!-- 或直接写：android:value="YOUR_KEY" --> <!-- 方式二：直接硬编码 -->
```

> **注意**：`<meta-data>` 必须放在 `<application>` 标签内。如果 Key 不正确，地图将无法正常浏览，所有查询功能都无法使用。

**注册 MapView（在宿主 `KuiklyRenderActivity` 或自定义 RenderView 注册处）：**

> Android 端地图 View 通过 `IKuiklyRenderViewExport` 注册，视图名为 `KRMapView`。

```kotlin
override fun registerExternalRenderView(kuiklyRenderExport: IKuiklyRenderExport) {
    super.registerExternalRenderView(kuiklyRenderExport)
    kuiklyRenderExport.renderViewExport(KRTencentMapView.VIEW_NAME, { context ->
        KRTencentMapView(context)
    })
}
```

**地图 SDK 隐私合规与初始化**：业务方自行调用原生 SDK API，**必须在创建任何 KRTencentMapView 实例前完成**：

```kotlin
// 建议在 Application.onCreate() 或用户同意隐私协议后调用
TencentMapInitializer.setAgreePrivacy(applicationContext, true)
TencentMapInitializer.start(applicationContext)
```

> **注意**：必须先同意隐私协议并 start，否则地图底图不会加载（白屏）。

### 3. iOS 端

在 Podfile 中添加：
```ruby
pod 'KuiklyMapIOS', :git => 'https://github.com/Kuikly-contrib/KuiklyMap.git', :branch => 'main'
```

**配置腾讯地图 Key 和隐私合规：**

> 开发者必须到[腾讯地图官网](https://lbs.qq.com/)申请开发者 Key。**必须在创建任何 KRMapView 实例前**完成隐私协议同意和 Key 设置。

```objc
// AppDelegate.m (UIKit) 或在 App init() (SwiftUI)
#import <QMapKit/QMapKit.h>

// 1. 同意隐私协议（必须，否则 SDK 禁用地图）
[[QMapServices sharedServices] setPrivacyAgreement:YES];
// 2. 设置 APIKey
[QMapServices sharedServices].APIKey = @"YOUR_TENCENT_MAP_KEY";
```

```swift
// SwiftUI App
import QMapKit

@main
struct iOSApp: App {
    init() {
        QMapServices.sharedServices().setPrivacyAgreement(true)
        QMapServices.sharedServices().apiKey = "YOUR_TENCENT_MAP_KEY"
    }
    // ...
}
```

**Info.plist 声明权限：**
```xml
<key>NSLocationWhenInUseUsageDescription</key>
<string>需要您的位置信息来提供地图定位服务</string>
```

> **iOS 无需手动注册**，框架按类名 `KRMapView` 自动发现并注册原生 View。如果 Key 未设置或错误，地图将无法正常浏览。

### 4. 鸿蒙端

**KMP 层依赖（在 `build.ohos.gradle.kts` 中）：**
```kotlin
dependencies {
    implementation("com.tencent.kuiklybase:KuiklyMap:0.0.2-2.0.21-KBA-010")
}
```

**原生层依赖（在 `oh-package.json5` 中）：**
```json5
"dependencies": {
  "@kuiklybase/kuikly-map-ohos": "latest"
}
```

**宿主额外依赖：**
```json5
"dependencies": {
  "@tencentmap/map": "latest",
  "@tencentmap/location_sdk": "1.1.0",
  "@tencentmap/base": "latest"
}
```

**`module.json5` 声明权限：**
```json5
"requestPermissions": [
  {
    "name": "ohos.permission.APPROXIMATELY_LOCATION"
  },
  {
    "name": "ohos.permission.LOCATION"
  },
  {
    "name": "ohos.permission.INTERNET"
  }
]
```

**注册 MapView：**
```typescript
import { KRMapView } from '@kuiklybase/kuikly-map-ohos';
import { getCustomRenderViewCreatorRegisterMap } from '@kuikly/render';

getCustomRenderViewCreatorRegisterMap().set(
  KRMapView.VIEW_NAME,
  () => new KRMapView(),
)
```

## API 文档

### 快速开始

```kotlin
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.ViewRef
import com.tencent.kuiklybase.map.TencentMap
import com.tencent.kuiklybase.map.TencentMapView

@Page("map_demo")
class MapDemoPage : BasePager() {

    private lateinit var mapRef: ViewRef<TencentMapView>

    override fun body(): ViewBuilder {
        val ctx = this
        return {
            TencentMap {
                ref { ctx.mapRef = it }
                attr {
                    center(39.984120, 116.307484)  // 北京中心
                    zoom(16f)
                    showsUserLocation(true)
                    showsBuildings(true)
                    showsTraffic(false)
                }
                event {
                    mapReady {
                        println("地图已就绪")
                        ctx.mapRef.view?.moveCamera(39.904202, 116.397394, 15f)
                    }
                    mapClick { params ->
                        println("点击: lat=${params.latitude}, lng=${params.longitude}")
                    }
                    cameraChangeFinished { params ->
                        println("相机移动结束: zoom=${params.zoom}")
                    }
                }
            }
        }
    }
}
```

### 属性（Attr）

通过 `TencentMap { attr { ... } }` 设置：

| 属性方法 | 类型 | 默认值 | 说明 |
|---------|------|--------|------|
| `center(latitude, longitude)` | `Double, Double` | 无 | 地图中心点坐标（GCJ-02） |
| `zoom(zoom)` | `Float` | `16f` | 缩放级别，范围通常 3～20 |
| `showsUserLocation(enabled)` | `Boolean` | `false` | 是否显示定位蓝点 |
| `followUserLocation(enabled)` | `Boolean` | `false` | 定位蓝点是否跟随设备移动并旋转 |
| `myLocationButtonEnabled(enabled)` | `Boolean` | `true` | 是否显示定位按钮 |
| `showsBuildings(enabled)` | `Boolean` | `true` | 是否显示建筑物 |
| `showsBuilding3d(enabled)` | `Boolean` | `true` | 是否显示 3D 楼块效果 |
| `showsPoi(enabled)` | `Boolean` | `true` | 是否显示 POI 标注 |
| `showsTraffic(enabled)` | `Boolean` | `false` | 是否显示实时路况 |
| `scrollGesturesEnabled(enabled)` | `Boolean` | `true` | 是否允许拖动手势 |
| `zoomGesturesEnabled(enabled)` | `Boolean` | `true` | 是否允许缩放手势 |
| `rotateGesturesEnabled(enabled)` | `Boolean` | `true` | 是否允许旋转手势 |
| `tiltGesturesEnabled(enabled)` | `Boolean` | `true` | 是否允许倾斜手势 |
| `allGesturesEnabled(enabled)` | `Boolean` | `true` | 一键开关所有手势（设置后会覆盖单项设置） |

### 方法（Method）

通过 `mapRef.view?.moveCamera(...)` 调用：

| 方法 | 参数 | 说明 |
|------|------|------|
| `moveCamera(latitude, longitude, zoom?)` | `Double, Double, Float?` | 动画移动到指定坐标，可选缩放级别 |

### 事件（Event）

通过 `TencentMap { event { ... } }` 订阅：

| 事件 | 回调参数 | 说明 |
|------|---------|------|
| `mapReady` | 无 | 地图视图已就绪，可以安全调用方法 |
| `mapLoaded` | 无 | 地图瓦片加载完成 |
| `mapClick` | `MapClickParams` | 点击地图空白处 |
| `mapLongClick` | `MapClickParams` | 长按地图空白处 |
| `mapPoiClick` | `MapPoiClickParams` | 点击地图上的 POI 标注 |
| `cameraChange` | `MapCameraChangeParams` | 相机正在移动 |
| `cameraChangeFinished` | `MapCameraChangeParams` | 相机移动结束 |
| `locationChanged` | `MapLocationChangedParams` | 定位蓝点位置更新（需 `showsUserLocation = true`） |
| `locationError` | `MapLocationErrorParams` | 定位蓝点位置更新失败 |

## 数据类

### MapClickParams

```kotlin
data class MapClickParams(
    val latitude: Double,
    val longitude: Double,
)
```

### MapPoiClickParams

```kotlin
data class MapPoiClickParams(
    val latitude: Double,
    val longitude: Double,
    val name: String,
    val poiId: String,
)
```

### MapCameraChangeParams

```kotlin
data class MapCameraChangeParams(
    val latitude: Double,
    val longitude: Double,
    val zoom: Float,
    val tilt: Float,
    val bearing: Float,
    val reason: String,   // "gesture" 手势触发 | "api" 程序调用
)
```

### MapLocationChangedParams

```kotlin
data class MapLocationChangedParams(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Double,
    val provider: String,  // "native" / "gps" / "network"
)
```

### MapLocationErrorParams

```kotlin
data class MapLocationErrorParams(
    val code: Int,
    val message: String,
)
```

## 平台差异

### 定位蓝点驱动方式

| 平台 | 方式 |
|------|------|
| Android | `TencentLocationManager.requestLocationUpdates()` 获取位置 → `LocationSource.OnLocationChangedListener.onLocationChanged(androidLocation)` 推送给地图 SDK |
| iOS | QMapKit 内置 `showsUserLocation` + `QUserTrackingMode`，`QMapViewDelegate.didUpdateUserLocation` 回调 |
| 鸿蒙 | `TencentLocationManager.startLocationUpdates()` 获取位置 → `mapController.setLocationInfo()` 推送给地图 SDK |

### 定位跟随模式

- **Android**：`LOCATION_TYPE_LOCATION_ROTATE`（跟随 + 自动移动到中心） vs `LOCATION_TYPE_LOCATION_ROTATE_NO_CENTER`（跟随但不移动中心）
- **iOS**：`QUserTrackingModeFollow`（跟随 + 移动到中心） vs `QUserTrackingModeNone`（不跟随）
- **鸿蒙**：通过 `isFollowed` 属性控制

### 手势能力

- **iOS 特有**：POI 显示通过 KVC 设置 `showsPoi`，可能因 SDK 版本不同生效情况有差异
- **鸿蒙特有**：长按和 POI 点击需要通过运行时能力检测（`addMapLongClickListener` / `addMapPoiClickListener`），不同 SDK 版本 API 可能不同

### 初始化

- **Android**：`TencentMapInitializer.setAgreePrivacy()` + `TencentMapInitializer.start()`，缺少此步骤会导致底图白屏
- **iOS**：`QMapServices.sharedServices.setPrivacyAgreement:YES` + 设置 `APIKey`
- **鸿蒙**：通过 `mapOnReady` 回调获取 `MapController`

## 使用注意事项

- **地图不在页面时必须销毁**：确保页面退出时 MapView 得到正确的 `onPause` / `onStop` / `onDestroy` 调用，否则可能内存泄漏
- **隐私合规**：Android 和 iOS 必须在显示地图前完成隐私协议同意，否则底图不加载
- **与定位 SDK 的协作**：地图 SDK 内置定位蓝点能力，但仅提供蓝点显示和简单位置回调。如需完整的单次定位、连续定位、地理围栏等能力，请结合 `KuiklyLocation` 使用
- **坐标系**：三端统一使用 GCJ-02 坐标系
- **Android minSdk**：Android 端最低支持 API 24（Android 7.0）
- **iOS deployment target**：最低支持 iOS 14.1

## 与 KuiklyLocation 协作示例

```kotlin
// 地图 SDK 显示蓝点 + 定位 SDK 提供完整定位能力
@Page("map_with_location")
class MapLocationDemoPage : BasePager() {

    private val locationModule: LocationModule
        get() = acquireModule(LocationModule.MODULE_NAME)
    private lateinit var mapRef: ViewRef<TencentMapView>

    override fun body(): ViewBuilder {
        val ctx = this
        return {
            TencentMap {
                ref { ctx.mapRef = it }
                attr {
                    center(39.984120, 116.307484)
                    zoom(16f)
                    showsUserLocation(true)  // 地图内置蓝点
                }
            }
        }
    }

    override fun created() {
        super.created()
        // 定位 SDK 做连续定位
        locationModule.setPrivacyPolicyAgreement(true) {
            locationModule.init(
                androidApiKey = "your_key",
                iosApiKey = "your_key",
                harmonyApiKey = "your_key",
                onSuccess = {
                    locationModule.requestPermissions { }
                },
                onError = { /* handle */ },
            )
        }
    }
}
```

## Demo 页面

仓库内提供了地图能力验证页 [MapDemoPage.kt](shared/src/commonMain/kotlin/com/example/myapplication/MapDemoPage.kt)，用于快速验证：

- **地图基础显示**：底图加载、中心点设置
- **图层控制**：建筑物、3D 楼块、POI 标注、实时路况
- **手势控制**：拖动、缩放、旋转、倾斜的独立开关
- **定位蓝点**：蓝点显示、跟随模式切换
- **地图事件**：点击、长按、POI 点击、相机移动等事件回调

路由：`map_demo`

Android 原生 Demo 参考：[TencentMapDemo_Android](TencentMapSDK/TencentMapDemo_Android/)  
iOS 原生 Demo 参考：[TencentMapDemo_iOS](TencentMapSDK/TencentMapDemo_iOS/)  
鸿蒙原生 Demo 参考：[TencentHMMapDemo_V2.1.2](TencentMapSDK/TencentHMMapDemo_V2.1.2/)

## 版本号规则

```text
发布坐标: {GROUP_ID}:{MODULE_NAME}:{MAVEN_VERSION}-{kotlinVersion}
示例:     com.tencent.kuiklybase:KuiklyMap:0.0.2-2.0.21
Android:  com.tencent.kuiklybase:KuiklyMapAndroid:0.0.2-2.0.21
iOS:      KuiklyMapIOS (CocoaPods)
鸿蒙:     com.tencent.kuiklybase:KuiklyMap:0.0.2-2.0.21-KBA-010
```

## Maven 仓库

```kotlin
maven("https://mirrors.tencent.com/repository/maven/kuikly")
```

## License

MIT
