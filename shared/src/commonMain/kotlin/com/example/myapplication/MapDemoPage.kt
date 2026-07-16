package com.example.myapplication

import com.example.myapplication.base.BasePager
import com.example.myapplication.base.bridgeModule
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewBuilder
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.base.ViewRef
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.directives.velse
import com.tencent.kuikly.core.reactive.handler.observable
import com.tencent.kuikly.core.views.Scroller
import com.tencent.kuikly.core.views.Text
import com.tencent.kuikly.core.views.View
import com.tencent.kuikly.core.views.compose.Button
import com.tencent.kuiklybase.location.Location
import com.tencent.kuiklybase.location.LocationModule
import com.tencent.kuiklybase.location.LocationRequest
import com.tencent.kuiklybase.location.RequestLevel
import com.tencent.kuiklybase.map.TencentMap
import com.tencent.kuiklybase.map.TencentMapView

@Page("map_demo", supportInLocal = true)
internal class MapDemoPage : BasePager() {

    private val locationModule: LocationModule
        get() = acquireModule(LocationModule.MODULE_NAME)

    private val locationManagerId: String by lazy {
        LocationModule.nextLocationManagerId().also { locationModule.createLocationManager(it) }
    }

    private lateinit var mapRef: ViewRef<TencentMapView>

    private var sdkStatus: String by observable("未初始化")
    private var permissionStatus: String by observable("unknown")
    private var mapStatus: String by observable("等待地图回调")
    private var latestLocationText: String by observable("暂无定位结果")
    private var latestErrorText: String by observable("无")
    private var continuousLocationRunning = false
    private var latestLocation: Location? = null
    private var mapReady = false
    private var sdkInitialized = false
    private var initialLocationLoading = false
    private var showsBuildings: Boolean by observable(true)
    private var showsBuilding3d: Boolean by observable(true)
    private var showsPoi: Boolean by observable(true)
    private var showsTraffic: Boolean by observable(false)
    private var scrollGesturesEnabled: Boolean by observable(true)
    private var zoomGesturesEnabled: Boolean by observable(true)
    private var rotateGesturesEnabled: Boolean by observable(true)
    private var tiltGesturesEnabled: Boolean by observable(true)
    private var latestMapEventText: String by observable("暂无地图事件")
    private var mapEnabled: Boolean by observable(false)
    private var initialLat: Double by observable(0.0)
    private var initialLng: Double by observable(0.0)

    override fun body(): ViewBuilder {
        val ctx = this
        return {
            attr {
                backgroundColor(Color(0xFFF5F6FA))
            }

            RouterNavBar {
                attr {
                    title = "TencentMap Demo"
                }
            }
            Scroller {
                attr{
                    flex(1f)
                }


            StatusCard("状态") {
                StatusText { "SDK：${ctx.sdkStatus}" }
                StatusText { "权限：${ctx.permissionStatus}" }
                StatusText { "地图：${ctx.mapStatus}" }
                StatusText { "最近错误：${ctx.latestErrorText}" }
            }

            View {
                attr {
                    margin(12f)
                    marginBottom(0f)
                    backgroundColor(Color.WHITE)
                    borderRadius(8f)
                }

                View {
                    attr {
                        margin(12f)
                        marginBottom(8f)
                    }
                    Text {
                        attr {
                            text("基础地图 + 定位演示")
                            fontSize(16f)
                            fontWeightSemiBold()
                            color(Color(0xFF111111))
                        }
                    }
                    Text {
                        attr {
                            text("先初始化定位 SDK 并授权；需要时可重新初始化，优先回到最近定位，没有缓存时再重新获取当前位置。")
                            fontSize(12f)
                            color(Color(0xFF666666))
                            marginTop(6f)
                        }
                    }
                }

                View {
                    attr {
                        height(300f)
                        marginLeft(12f)
                        marginRight(12f)
                        marginBottom(12f)
                        backgroundColor(Color(0xFFF0F3F8))
                        borderRadius(8f)
                        allCenter()
                    }
                    vif({ ctx.mapEnabled }) {
                    TencentMap {
                        ref {
                            ctx.mapRef = it
                        }
                        attr {
                            absolutePosition(0f, 0f, 0f, 0f)
                            center(ctx.initialLat, ctx.initialLng)
                            zoom(16f)
                            showsUserLocation(true)
//                            followUserLocation(true)
                            myLocationButtonEnabled(true)
                            showsBuildings(ctx.showsBuildings)
                            showsBuilding3d(ctx.showsBuilding3d)
                            showsPoi(ctx.showsPoi)
                            showsTraffic(ctx.showsTraffic)
                            scrollGesturesEnabled(ctx.scrollGesturesEnabled)
                            zoomGesturesEnabled(ctx.zoomGesturesEnabled)
                            rotateGesturesEnabled(ctx.rotateGesturesEnabled)
                            tiltGesturesEnabled(ctx.tiltGesturesEnabled)
                        }
                        event {
                            mapReady {
                                ctx.mapReady = true
                                ctx.mapStatus = "地图已准备（当前位置：${ctx.initialLat}, ${ctx.initialLng}）"
                                ctx.latestMapEventText = "mapReady"
                            }
                            mapLoaded {
                                ctx.latestMapEventText = "mapLoaded"
                            }
                            mapClick { params ->
                                ctx.latestMapEventText = "点击地图 lat=${params.latitude}, lng=${params.longitude}"
                            }
                            mapLongClick { params ->
                                ctx.latestMapEventText = "长按地图 lat=${params.latitude}, lng=${params.longitude}"
                            }
                            mapPoiClick { params ->
                                ctx.latestMapEventText = "点击POI name=${params.name}, poiId=${params.poiId}, lat=${params.latitude}, lng=${params.longitude}"
                            }
                            cameraChange { params ->
                                ctx.latestMapEventText = "相机移动中 lat=${params.latitude}, lng=${params.longitude}, zoom=${params.zoom}, tilt=${params.tilt}, bearing=${params.bearing}, reason=${params.reason}"
                            }
                            cameraChangeFinished { params ->
                                ctx.latestMapEventText = "相机移动结束 lat=${params.latitude}, lng=${params.longitude}, zoom=${params.zoom}, tilt=${params.tilt}, bearing=${params.bearing}, reason=${params.reason}"
                            }
                            locationChanged { params ->
                                ctx.mapStatus = if (ctx.continuousLocationRunning) "连续定位中" else "地图已同步到当前位置"
                                ctx.latestErrorText = "无"
                                ctx.latestLocationText = buildString {
                                    append("lat=${params.latitude}")
                                    append("\nlng=${params.longitude}")
                                    append("\naccuracy=${params.accuracy}")
                                    append("\nprovider=${params.provider}")
                                }
                            }
                            locationError { error ->
                                ctx.mapStatus = "位置更新异常"
                                ctx.latestErrorText = "${error.code}: ${error.message}"
                            }
                        }
                    }
                    }
                    velse {
                        Text {
                            attr {
                                text("点击\"初始化定位 SDK\"完成后将在此显示地图")
                                fontSize(13f)
                                color(Color(0xFF888888))
                                textAlignCenter()
                            }
                        }
                    }
                }
            }

            StatusCard("操作") {
                ActionRow(
                    "初始化定位 SDK",
                    "申请定位权限",
                    { ctx.onInitLocationSdk() },
                    { ctx.onRequestPermissions() },
                )
                ActionRow(
                    "开始连续定位",
                    "停止连续定位",
                    { ctx.onStartContinuousLocation() },
                    { ctx.onStopContinuousLocation(showToast = true) },
                )
                ActionRow(
                    "重新初始化",
                    "飞到腾讯大厦",
                    { ctx.onReinitializeMapLocation() },
                    {
                        if (ctx.mapEnabled && ctx::mapRef.isInitialized) {
                            ctx.mapRef.view?.moveCamera(22.540780, 113.934721, 17f)
                        } else {
                            ctx.bridgeModule.toast("请先初始化定位 SDK")
                        }
                    },
                )
            }

            StatusCard("地图显示") {
                StatusText {
                    buildString {
                        append("建筑物：")
                        append(if (ctx.showsBuildings) "开" else "关")
                        append("｜3D楼块：")
                        append(if (ctx.showsBuilding3d) "开" else "关")
                        append("｜POI：")
                        append(if (ctx.showsPoi) "开" else "关")
                        append("｜路况：")
                        append(if (ctx.showsTraffic) "开" else "关")
                    }
                }
                ActionRow(
                    "打开建筑物",
                    "关闭建筑物",
                    { ctx.showsBuildings = true },
                    { ctx.showsBuildings = false },
                )
                ActionRow(
                    "打开3D楼块",
                    "关闭3D楼块",
                    { ctx.showsBuilding3d = true },
                    { ctx.showsBuilding3d = false },
                )
                ActionRow(
                    "打开POI",
                    "关闭POI",
                    { ctx.showsPoi = true },
                    { ctx.showsPoi = false },
                )
                ActionRow(
                    "打开路况",
                    "关闭路况",
                    { ctx.showsTraffic = true },
                    { ctx.showsTraffic = false },
                )
            }

            StatusCard("手势控制") {
                StatusText {
                    buildString {
                        append("拖动：")
                        append(if (ctx.scrollGesturesEnabled) "开" else "关")
                        append("｜缩放：")
                        append(if (ctx.zoomGesturesEnabled) "开" else "关")
                        append("｜旋转：")
                        append(if (ctx.rotateGesturesEnabled) "开" else "关")
                        append("｜倾斜：")
                        append(if (ctx.tiltGesturesEnabled) "开" else "关")
                    }
                }
                ActionRow(
                    "打开拖动",
                    "关闭拖动",
                    { ctx.scrollGesturesEnabled = true },
                    { ctx.scrollGesturesEnabled = false },
                )
                ActionRow(
                    "打开缩放",
                    "关闭缩放",
                    { ctx.zoomGesturesEnabled = true },
                    { ctx.zoomGesturesEnabled = false },
                )
                ActionRow(
                    "打开旋转",
                    "关闭旋转",
                    { ctx.rotateGesturesEnabled = true },
                    { ctx.rotateGesturesEnabled = false },
                )
                ActionRow(
                    "打开倾斜",
                    "关闭倾斜",
                    { ctx.tiltGesturesEnabled = true },
                    { ctx.tiltGesturesEnabled = false },
                )
            }

            StatusCard("地图事件") {
                StatusText { ctx.latestMapEventText }
            }

            StatusCard("定位结果") {
                StatusText { ctx.latestLocationText }
            }

//            StatusCard("说明") {
//                StatusText("1. Android 宿主需在 local.properties 中配置 mapsdk.key")
//                StatusText("2. 页面名为 map_demo，可直接从 router 页面打开")
//                StatusText("3. 地图不再自己定位，位置由 LocationModule 连续定位后推送")
//            }
//
//            View {
//                attr {
//                    height(24f)
//                }
//            }
}
        }
    }

    override fun created() {
        super.created()
        refreshPermissionStatus()
    }

    override fun pageDidDisappear() {
        super.pageDidDisappear()
        onStopContinuousLocation(showToast = false)
    }

    private fun onInitLocationSdk() {
        val commonKey = pageData.params.optString("locationApiKey").ifBlank {
            "YourKey"
        }
        sdkStatus = "初始化中"
        locationModule.setPrivacyPolicyAgreement(true) {
            locationModule.init(
                androidApiKey = commonKey,
                iosApiKey = commonKey,
                harmonyApiKey = commonKey,
                onSuccess = {
                    sdkInitialized = true
                    sdkStatus = "初始化完成"
                    latestErrorText = "无"
                    bridgeModule.toast("定位 SDK 初始化完成，开始获取当前位置")
                    fetchInitialLocationAndShowMap()
                },
                onError = { error ->
                    sdkStatus = "初始化失败"
                    latestErrorText = "${error.code.wireName}: ${error.message}"
                    bridgeModule.toast("初始化失败：${error.message}")
                },
            )
        }
    }

    private fun fetchInitialLocationAndShowMap() {
        if (initialLocationLoading) return
        initialLocationLoading = true
        mapStatus = "获取初始位置中"
        locationModule.getLastLocation(locationManagerId) { cachedLocation ->
            val cachedLat = cachedLocation?.latitude
            val cachedLng = cachedLocation?.longitude
            if (cachedLocation != null && cachedLat != null && cachedLng != null) {
                latestLocation = cachedLocation
                initialLat = cachedLat
                initialLng = cachedLng
                latestLocationText = buildString {
                    append("lat=$cachedLat")
                    append("\nlng=$cachedLng")
                    append("\naccuracy=${cachedLocation.accuracy}")
                    append("\nsource=${cachedLocation.source.wireName}")
                }
                mapEnabled = true
                initialLocationLoading = false
                mapStatus = "已定位到当前位置"
            } else {
                locationModule.startSingleLocation(
                    managerId = locationManagerId,
                    request = LocationRequest(requestLevel = RequestLevel.ADMIN_AREA, singleLocationTimeoutMs = 15000),
                    onSuccess = { location ->
                        val lat = location.latitude
                        val lng = location.longitude
                        initialLocationLoading = false
                        if (lat != null && lng != null) {
                            latestLocation = location
                            initialLat = lat
                            initialLng = lng
                            latestLocationText = buildString {
                                append("lat=$lat")
                                append("\nlng=$lng")
                                append("\naccuracy=${location.accuracy}")
                                append("\nsource=${location.source.wireName}")
                            }
                            mapEnabled = true
                            mapStatus = "已定位到当前位置"
                        } else {
                            mapStatus = "当前位置无效"
                            latestErrorText = "lat/lng 为 null"
                        }
                    },
                    onError = { error ->
                        initialLocationLoading = false
                        mapStatus = "当前位置获取失败"
                        latestErrorText = "${error.code.wireName}: ${error.message}"
                        bridgeModule.toast("获取当前位置失败：${error.message}")
                    },
                )
            }
        }
    }

    private fun onRequestPermissions() {
        locationModule.requestPermissions { result ->
            permissionStatus = result?.optString("status") ?: "unknown"
            if (permissionStatus == "authorized") {
                trySyncInitialLocationFromModule()
            }
            bridgeModule.toast(
                if (permissionStatus == "authorized") {
                    "定位权限已授权"
                } else {
                    "定位权限状态：$permissionStatus"
                },
            )
        }
    }

    private fun onStartContinuousLocation() {
        if (continuousLocationRunning) {
            bridgeModule.toast("连续定位已在运行")
            return
        }
        if (permissionStatus != "authorized") {
            latestErrorText = "请先授权定位权限"
            bridgeModule.toast("请先授权定位权限")
            return
        }
        latestErrorText = "无"
        mapStatus = "启动连续定位中"
        continuousLocationRunning = true
        locationModule.startContinuousLocation(
            managerId = locationManagerId,
            request = LocationRequest(requestLevel = RequestLevel.ADMIN_AREA, intervalMs = 2000),
            onLocation = { location ->
                latestLocation = location
                syncLocationToMap(location)
            },
            onError = { error ->
                continuousLocationRunning = false
                mapStatus = "连续定位异常"
                latestErrorText = "${error.code.wireName}: ${error.message}"
            },
        )
    }

    private fun onStopContinuousLocation(showToast: Boolean) {
        if (!continuousLocationRunning) {
            if (showToast) {
                bridgeModule.toast("连续定位未启动")
            }
            return
        }
        locationModule.stopContinuousLocation(locationManagerId) {
            continuousLocationRunning = false
            mapStatus = if (latestLocation == null) "地图已准备" else "已停止连续定位"
            if (showToast) {
                bridgeModule.toast("已停止连续定位")
            }
        }
    }

    private fun syncLocationToMap(location: Location) {
        val latitude = location.latitude ?: return
        val longitude = location.longitude ?: return
        mapStatus = if (continuousLocationRunning) "连续定位中" else "已定位到当前位置"
        latestErrorText = "无"
        latestLocation = location
        latestLocationText = buildString {
            append("lat=$latitude")
            append("\nlng=$longitude")
            append("\naccuracy=${location.accuracy}")
            append("\nsource=${location.source.wireName}")
        }
        if (mapEnabled && ::mapRef.isInitialized) {
            mapRef.view?.moveCamera(latitude, longitude, 16f)
        }
    }

    private fun trySyncInitialLocationFromModule() {
        if (!mapReady || !sdkInitialized || permissionStatus != "authorized" || initialLocationLoading || latestLocation != null) {
            return
        }
        initialLocationLoading = true
        mapStatus = "获取当前位置中"
        locationModule.getLastLocation(locationManagerId) { cachedLocation ->
            if (cachedLocation != null) {
                initialLocationLoading = false
                syncLocationToMap(cachedLocation)
            } else {
                requestInitialLocationFromModule()
            }
        }
    }

    private fun requestInitialLocationFromModule() {
        locationModule.startSingleLocation(
            managerId = locationManagerId,
            request = LocationRequest(requestLevel = RequestLevel.ADMIN_AREA, singleLocationTimeoutMs = 15000),
            onSuccess = { location ->
                initialLocationLoading = false
                syncLocationToMap(location)
            },
            onError = { error ->
                initialLocationLoading = false
                mapStatus = "当前位置获取失败"
                latestErrorText = "${error.code.wireName}: ${error.message}"
            },
        )
    }

    private fun onReinitializeMapLocation() {
        val cached = latestLocation
        val cachedLat = cached?.latitude
        val cachedLng = cached?.longitude
        if (cached != null && cachedLat != null && cachedLng != null) {
            if (mapEnabled && ::mapRef.isInitialized) {
                mapRef.view?.moveCamera(cachedLat, cachedLng, 16f)
            } else {
                initialLat = cachedLat
                initialLng = cachedLng
                mapEnabled = true
            }
            mapStatus = "已重新定位到最近位置"
            latestErrorText = "无"
            return
        }
        latestLocation = null
        initialLocationLoading = false
        if (sdkInitialized) {
            fetchInitialLocationAndShowMap()
        } else {
            bridgeModule.toast("请先初始化定位 SDK")
        }
    }

    private fun refreshPermissionStatus() {
        locationModule.checkPermissions { result ->
            permissionStatus = result?.optString("status") ?: "unknown"
            trySyncInitialLocationFromModule()
        }
    }
}

private fun ViewContainer<*, *>.StatusCard(title: String, children: ViewContainer<*, *>.() -> Unit) {
    View {
        attr {
            margin(12f)
            marginBottom(0f)
            padding(12f)
            backgroundColor(Color.WHITE)
            borderRadius(8f)
        }
        Text {
            attr {
                text(title)
                fontSize(15f)
                fontWeightSemiBold()
                color(Color(0xFF111111))
                marginBottom(8f)
            }
        }
        children()
    }
}

private fun ViewContainer<*, *>.StatusText(text: String) {
    Text {
        attr {
            this.text(text)
            fontSize(13f)
            color(Color(0xFF333333))
            marginBottom(6f)
        }
    }
}

private fun ViewContainer<*, *>.StatusText(dynamic: () -> String) {
    Text {
        attr {
            text(dynamic())
            fontSize(13f)
            color(Color(0xFF333333))
            marginBottom(6f)
        }
    }
}

private fun ViewContainer<*, *>.ActionRow(leftText: String, rightText: String, leftClick: () -> Unit, rightClick: () -> Unit) {
    View {
        attr {
            flexDirectionRow()
            marginTop(6f)
            marginBottom(6f)
        }
        Button {
            attr {
                flex(1f)
                height(40f)
                marginRight(6f)
                borderRadius(6f)
                backgroundColor(Color(0xFFAD37FE))
                titleAttr {
                    text(leftText)
                    fontSize(13f)
                    color(Color.WHITE)
                }
            }
            event {
                click {
                    leftClick()
                }
            }
        }
        Button {
            attr {
                flex(1f)
                height(40f)
                marginLeft(6f)
                borderRadius(6f)
                backgroundColor(Color(0xFF23D3FD))
                titleAttr {
                    text(rightText)
                    fontSize(13f)
                    color(Color.WHITE)
                }
            }
            event {
                click {
                    rightClick()
                }
            }
        }
    }
}
