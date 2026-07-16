# KuiklyMapOhos

HarmonyOS 端地图组件，对接腾讯鸿蒙地图 SDK (`@tencentmap/map`)，为 Kuikly 框架提供原生地图展示能力。

## 安装

在 `oh-package.json5` 的 `dependencies` 中添加本地引用：

```json5
{
  "dependencies": {
    "@kuiklybase/kuikly-map-ohos": "latest"
  }
}
```

或项目根目录执行:
`ohpm install @kuiklybase/kuikly-map-ohos`

### 依赖要求

- `@kuikly-open/render` >= `2.16.0`
- `@tencentmap/map` = latest
- `@tencentmap/location_sdk` = `1.1.0`
- `@tencentmap/base` = latest
- `compatibleSdkVersion` >= `12`
- `compatibleSdkType` = `OpenHarmony`

### 权限配置

在宿主应用的 `module.json5` 中添加权限：

```json5
{
  "module": {
    "requestPermissions": [
      {
        "name": "ohos.permission.APPROXIMATELY_LOCATION",
        "reason": "$string:fuzzy_location_permission",
        "usedScene": {
          "abilities": ["EntryAbility"],
          "when": "inuse"
        }
      },
      {
        "name": "ohos.permission.LOCATION",
        "reason": "$string:location_permission",
        "usedScene": {
          "abilities": ["EntryAbility"],
          "when": "inuse"
        }
      },
      {
        "name": "ohos.permission.INTERNET"
      }
    ]
  }
}
```

## 模块注册

在宿主应用中注册 `KRMapView`：

```typescript
import { KRMapView } from '@kuiklybase/kuikly-map-ohos';
import { getCustomRenderViewCreatorRegisterMap } from '@kuikly-open/render';

getCustomRenderViewCreatorRegisterMap().set(
  KRMapView.VIEW_NAME,
  () => new KRMapView(),
);
```

视图名：

```typescript
KRMapView.VIEW_NAME  // => 'KRMapView'
```

## 平台差异

- 定位蓝点通过 `@tencentmap/location_sdk` 的 `TencentLocationManager` 驱动，相对地图 SDK 独立
- 长按和 POI 点击通过运行时能力检测兼容不同 SDK 版本
- 手势控制：移动/缩放/旋转/倾斜均通过 `mapController` 的 `UiSetting` 独立控制

## License

MIT
