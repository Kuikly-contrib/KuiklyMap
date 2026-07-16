package com.example.myapplication

import com.example.myapplication.base.BasePager
import com.example.myapplication.base.bridgeModule
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.Color
import com.tencent.kuikly.core.base.ViewBuilder
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.directives.vfor
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.reactive.handler.observable
import com.tencent.kuikly.core.reactive.handler.observableList
import com.tencent.kuikly.core.views.Scroller
import com.tencent.kuikly.core.views.Text
import com.tencent.kuikly.core.views.View
import com.tencent.kuikly.core.views.compose.Button
import com.tencent.kuiklybase.location.Geofence
import com.tencent.kuiklybase.location.GeofenceTransition
import com.tencent.kuiklybase.location.Location
import com.tencent.kuiklybase.location.IosDesiredAccuracy
import com.tencent.kuiklybase.location.LocationCoordinate
import com.tencent.kuiklybase.location.LocationModule
import com.tencent.kuiklybase.location.LocationRequest
import com.tencent.kuiklybase.location.LocationUtils
import com.tencent.kuiklybase.location.RequestLevel

@Page("location_demo", supportInLocal = true)
internal class LocationDemoPage : BasePager() {

    private val locationModule: LocationModule
        get() = acquireModule(LocationModule.MODULE_NAME)

    // 定位与围栏共用一套 managerId；首次访问时惰性创建对应的 Native 实例。
    private val locationManagerId: String by lazy {
        LocationModule.nextLocationManagerId().also { locationModule.createLocationManager(it) }
    }
    private val geofenceManagerId: String by lazy {
        LocationModule.nextGeofenceManagerId().also { locationModule.createGeofenceManager(it) }
    }

    // 测试围栏：以腾讯大厦（GCJ02）为圆心，半径 500 米。
    private val testFenceCenter = LocationCoordinate(latitude = 22.540780, longitude = 113.934721)
    // 测试围栏：以用户当前位置为圆心，半径 500 米，用于验证"已在围栏内"场景。
    private val myLocationFenceCenter = LocationCoordinate(latitude = 22.540492, longitude = 113.86583)

    private var sdkStatus: String by observable("未初始化")
    private var permissionStatus: String by observable("unknown")
    private var latestLocationText: String by observable("暂无定位结果")
    private var latestErrorText: String by observable("无")
    private var continuousStatusText: String by observable("未开始")
    private var continuousCount: Int by observable(0)
    private var singleRequestRunning = false
    private var continuousRequestRunning = false
    private var geofenceWatching = false
    private var geofenceStatusText: String by observable("未创建")
    private var geofenceEventCount: Int by observable(0)

    // 最新一次定位结果（供坐标工具等本地计算复用）
    private var latestLocation: Location? = null
    private var sdkVersionText: String by observable("—")
    private var buildVersionText: String by observable("—")
    private var oaidText: String by observable("—")
    private var gpsSupportText: String by observable("—")
    private var privacyStateText: String by observable("—")
    private var poiText: String by observable("（请先执行 POI 级别定位）")
    private var distanceText: String by observable("（先定位再用坐标工具）")
    private var allFencesText: String by observable("（暂无围栏）")
    private var deviceStatusText: String by observable("未订阅")
    private var statusWatching = false
    private var orientationText: String by observable("未订阅")
    private var orientationWatching = false

    internal val logs by observableList<LocationLogItem>()

    override fun body(): ViewBuilder {
        val ctx = this
        return {
            attr {
                backgroundColor(Color(0xFFF5F6FA))
            }

            RouterNavBar {
                attr {
                    title = "Location Demo"
                }
            }

            Scroller {
                attr {
                    flex(1f)
                }

                SectionCard("状态") {
                    InfoText { "SDK：" + ctx.sdkStatus }
                    InfoText { "权限：" + ctx.permissionStatus }
                    InfoText { "连续定位：" + ctx.continuousStatusText + "（回调 " + ctx.continuousCount + " 次）" }
                    InfoText { "围栏：" + ctx.geofenceStatusText + "（触发 " + ctx.geofenceEventCount + " 次）" }
                    InfoText { "最近错误：" + ctx.latestErrorText }
                }

                SectionCard("初始化") {
                    ActionRow(
                        "同意隐私 + 初始化",
                        "申请定位权限",
                        { ctx.onInitSdk() },
                        { ctx.onRequestPermissions() },
                    )
                }

                SectionCard("SDK 信息") {
                    InfoText { "版本：" + ctx.sdkVersionText }
                    InfoText { "构建：" + ctx.buildVersionText }
                    InfoText { "OAID：" + ctx.oaidText }
                    InfoText { "GPS 支持：" + ctx.gpsSupportText }
                    InfoText { "隐私状态：" + ctx.privacyStateText }
                    ActionRow(
                        "查询版本/构建",
                        "查询隐私状态",
                        { ctx.onQueryVersions() },
                        { ctx.onQueryPrivacy() },
                    )
                    ActionRow(
                        "查询 OAID",
                        "查询 GPS 支持",
                        { ctx.onQueryOaid() },
                        { ctx.onQueryGps() },
                    )
                }

                SectionCard("定位") {
                    ActionRow(
                        "单次定位",
                        "最近一次定位",
                        { ctx.onSingleLocation() },
                        { ctx.onGetLastLocation() },
                    )
                    ActionRow(
                        "开始连续定位",
                        "停止连续定位",
                        { ctx.onStartContinuousLocation() },
                        { ctx.onStopContinuousLocation() },
                    )
                    ActionRow(
                        "POI 级别定位",
                        "频率→5s",
                        { ctx.onPoiLocation() },
                        { ctx.onChangeInterval(5000L) },
                    )
                }

                SectionCard("地理围栏") {
                    InfoText("围栏中心：腾讯大厦，半径 500m")
                    ActionRow(
                        "添加测试围栏",
                        "移除全部围栏",
                        { ctx.onAddTestGeofence() },
                        { ctx.onRemoveAllGeofences() },
                    )
                    ActionRow(
                        "添加当前位置围栏",
                        "移除 my-fence",
                        { ctx.onAddMyLocationFence() },
                        { ctx.onRemoveMyFence() },
                    )
                    ActionRow(
                        "添加多边形围栏",
                        "添加行政区围栏",
                        { ctx.onAddPolygon() },
                        { ctx.onAddDistrict() },
                    )
                    ActionRow(
                        "获取所有围栏",
                        "移除 test-fence",
                        { ctx.onGetAllFences() },
                        { ctx.onRemoveOneFence() },
                    )
                    InfoText { "当前围栏：\n" + ctx.allFencesText }
                }

                SectionCard("坐标工具（本地计算）") {
                    InfoText("无需联网，用最近一次定位结果演示距离/包含判断：")
                    InfoText { ctx.distanceText }
                    ActionRow(
                        "算到围栏中心距离",
                        "判断是否进围栏",
                        { ctx.onDistanceToFence() },
                        { ctx.onContainsTest() },
                    )
                }

                SectionCard("设备状态") {
                    InfoText { ctx.deviceStatusText }
                    ActionRow(
                        "订阅设备状态",
                        "清除状态",
                        { ctx.onWatchStatus() },
                        { ctx.deviceStatusText = "未订阅" },
                    )
                }

                SectionCard("iOS 专属 · 权限与精度") {
                    InfoText("以下接口仅 iOS 生效，Android/Harmony 会回调 unsupportedOnThisPlatform")
                    ActionRow(
                        "iOS 使用期间授权",
                        "iOS 始终授权",
                        { ctx.onRequestIosWhenInUse() },
                        { ctx.onRequestIosAlways() },
                    )
                    ActionRow(
                        "查询精度授权",
                        "请求临时全精度",
                        { ctx.onGetIosAccuracyAuth() },
                        { ctx.onRequestIosTempFull() },
                    )
                }

                SectionCard("iOS 专属 · 设备朝向") {
                    InfoText { "朝向：" + ctx.orientationText }
                    ActionRow(
                        "订阅设备朝向",
                        "取消订阅朝向",
                        { ctx.onWatchOrientation() },
                        { ctx.onStopOrientation() },
                    )
                    ActionRow(
                        "关闭校准面板",
                        "",
                        { ctx.onDismissHeadingCalibration() },
                        {},
                    )
                }

                SectionCard("iOS 专属 · 围栏增强") {
                    InfoText("iOS 围栏需先 startGeofenceMonitoring 才生效")
                    ActionRow(
                        "开始围栏监控",
                        "停止围栏监控",
                        { ctx.onStartIosGeofenceMonitoring() },
                        { ctx.onStopIosGeofenceMonitoring() },
                    )
                    ActionRow(
                        "坐标是否在围栏内",
                        "包含坐标的围栏",
                        { ctx.onIosIsInside() },
                        { ctx.onIosRegionsContaining() },
                    )
                    ActionRow(
                        "设置围栏期望精度",
                        "iOS 附加数据",
                        { ctx.onSetIosGeofenceAccuracy() },
                        { ctx.onSetIosExtraData() },
                    )
                }

                SectionCard("定位结果") {
                    Text {
                        attr {
                            fontSize(13f)
                            color(Color(0xFF222222))
                            text(ctx.latestLocationText)
                        }
                    }
                }

                SectionCard("日志") {
                    ActionRow("清空日志", "清空结果", { ctx.logs.clear() }, { ctx.clearLocationState() })
                    vif({ ctx.logs.isEmpty() }) {
                        Text {
                            attr {
                                fontSize(13f)
                                color(Color(0xFF999999))
                                text("(空)")
                            }
                        }
                    }
                    vfor({ ctx.logs }) { item ->
                        View {
                            attr {
                                paddingTop(6f)
                                paddingBottom(6f)
                            }
                            Text {
                                attr {
                                    fontSize(13f)
                                    color(Color(0xFFAD37FE))
                                    text("# ${item.tag}")
                                }
                            }
                            Text {
                                attr {
                                    fontSize(12f)
                                    color(Color(0xFF333333))
                                    marginTop(2f)
                                    text(item.content)
                                }
                            }
                            Divider()
                        }
                    }
                }

                View {
                    attr { height(32f) }
                }
            }
        }
    }

    // ---------- 初始化 ----------

    private fun onInitSdk() {
        val commonKey = "YourKey"
        val androidKey = commonKey
        val iosKey = commonKey
        val harmonyApiKey = commonKey
        sdkStatus = "初始化中"
        locationModule.setPrivacyPolicyAgreement(true) {
            appendLog("setPrivacy", "agreed=true")
            locationModule.init(
                androidApiKey = androidKey.takeIf { it.isNotBlank() },
                iosApiKey = iosKey.takeIf { it.isNotBlank() },
                harmonyApiKey = harmonyApiKey.takeIf { it.isNotBlank() },
                onSuccess = {
                    sdkStatus = "初始化完成"
                    latestErrorText = "无"
                    appendLog("sdk.init", "SDK 初始化完成")
                    bridgeModule.toast("SDK 初始化完成")
                },
                onError = { error ->
                    sdkStatus = "初始化失败"
                    latestErrorText = "${error.code.wireName}: ${error.message}"
                    appendLog("sdk.init.error", latestErrorText)
                    bridgeModule.toast("初始化失败：${error.message}")
                },
            )
        }
    }

    private fun onRequestPermissions() {
        locationModule.requestPermissions { result ->
            val status = result?.optString("status") ?: "unknown"
            permissionStatus = status
            latestErrorText = if (status == "authorized") "无" else permissionMessage(status)
            appendLog("requestPermissions", result.pretty())
            bridgeModule.toast(if (status == "authorized") "已授权" else permissionMessage(status))
        }
    }

    // ---------- 定位 ----------

    private fun onSingleLocation() {
        if (singleRequestRunning) {
            bridgeModule.toast("单次定位进行中")
            return
        }
        ensurePermission {
            singleRequestRunning = true
            sdkStatus = "定位中"
            latestErrorText = "无"
            locationModule.startSingleLocation(
                managerId = locationManagerId,
                request = LocationRequest(requestLevel = RequestLevel.ADMIN_AREA, singleLocationTimeoutMs = 15000),
                onSuccess = { location ->
                    singleRequestRunning = false
                    sdkStatus = "单次定位成功"
                    updateLocationState(location)
                    appendLog("single.success", formatLocation(location))
                },
                onError = { error ->
                    singleRequestRunning = false
                    sdkStatus = "单次定位失败"
                    latestErrorText = "${error.code.wireName}: ${error.message}"
                    appendLog("single.error", latestErrorText)
                    bridgeModule.toast(error.message.ifBlank { "定位失败" })
                },
            )
        }
    }

    private fun onGetLastLocation() {
        locationModule.getLastLocation(locationManagerId) { location ->
            if (location == null) {
                appendLog("getLastLocation", "暂无缓存")
                bridgeModule.toast("暂无缓存定位结果")
            } else {
                updateLocationState(location)
                appendLog("getLastLocation", formatLocation(location))
            }
        }
    }

    private fun onStartContinuousLocation() {
        if (continuousRequestRunning) {
            bridgeModule.toast("连续定位已在运行")
            return
        }
        ensurePermission {
            continuousRequestRunning = true
            continuousStatusText = "运行中"
            latestErrorText = "无"
            appendLog("continuous.start", "intervalMs=2000")
            locationModule.startContinuousLocation(
                managerId = locationManagerId,
                request = LocationRequest(requestLevel = RequestLevel.ADMIN_AREA, intervalMs = 2000),
                onLocation = { location ->
                    continuousCount += 1
                    updateLocationState(location)
                    appendLog("continuous.onLocation", formatLocation(location))
                },
                onError = { error ->
                    continuousRequestRunning = false
                    continuousStatusText = "异常中断"
                    latestErrorText = "${error.code.wireName}: ${error.message}"
                    appendLog("continuous.error", latestErrorText)
                },
            )
        }
    }

    private fun onStopContinuousLocation() {
        locationModule.stopContinuousLocation(locationManagerId) {
            continuousRequestRunning = false
            continuousStatusText = "已停止"
            appendLog("continuous.stop", "ok")
            bridgeModule.toast("已停止连续定位")
        }
    }

    /** POI 级别定位：requestLevel=POI，返回周边兴趣点。 */
    private fun onPoiLocation() {
        ensurePermission {
            latestErrorText = "无"
            appendLog("single.poi", "requestLevel=POI")
            locationModule.startSingleLocation(
                managerId = locationManagerId,
                request = LocationRequest(requestLevel = RequestLevel.POI, singleLocationTimeoutMs = 15000),
                onSuccess = { location ->
                    latestLocation = location
                    updateLocationState(location)
                    poiText = buildString {
                        if (location.poiList.isEmpty()) {
                            append("未返回 POI")
                        } else {
                            location.poiList.take(5).forEachIndexed { index, poi ->
                                append("${index + 1}. ${poi.name ?: "—"}")
                                poi.distance?.let { append("（${it.toInt()}m）") }
                                append("\n")
                            }
                        }
                    }
                    appendLog("single.poi.success", "poiCount=${location.poiList.size}")
                },
                onError = { error ->
                    latestErrorText = "${error.code.wireName}: ${error.message}"
                    appendLog("single.poi.error", latestErrorText)
                },
            )
        }
    }

    /** 运行时调整连续定位回调间隔（仅 Android 生效，iOS 抛 unsupported）。 */
    private fun onChangeInterval(intervalMs: Long) {
        locationModule.changeCallbackInterval(
            managerId = locationManagerId,
            intervalMs = intervalMs,
            onSuccess = { appendLog("changeInterval", "intervalMs=$intervalMs ok") },
            onError = { error ->
                appendLog("changeInterval.error", "${error.code.wireName}: ${error.message}")
                bridgeModule.toast("调整频率失败：${error.message}")
            },
        )
    }

    // ---------- SDK 信息 ----------

    private fun onQueryVersions() {
        locationModule.getVersion { v ->
            sdkVersionText = v
            appendLog("getVersion", "version=$v")
        }
        locationModule.getBuildVersion { b ->
            buildVersionText = b
            appendLog("getBuildVersion", "build=$b")
        }
    }

    private fun onQueryPrivacy() {
        locationModule.getPrivacyPolicyAgreement { agreed ->
            privacyStateText = if (agreed) "已同意" else "未同意"
            appendLog("getPrivacy", "agreed=$agreed")
        }
    }

    private fun onQueryOaid() {
        locationModule.getOaid(
            onSuccess = { oaid ->
                oaidText = oaid.ifBlank { "（空）" }
                appendLog("getOaid", "oaid=$oaid")
            },
            onError = { error ->
                oaidText = "不支持"
                appendLog("getOaid.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    private fun onQueryGps() {
        locationModule.isSupportGps(
            onSuccess = { support ->
                gpsSupportText = if (support) "支持" else "不支持"
                appendLog("isSupportGps", "support=$support")
            },
            onError = { error ->
                gpsSupportText = "不支持"
                appendLog("isSupportGps.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    // ---------- 坐标工具（本地计算，无需 Native）----------

    private fun onDistanceToFence() {
        val from = latestLocation
        if (from == null || from.latitude == null || from.longitude == null) {
            bridgeModule.toast("请先执行一次定位")
            return
        }
        val distance = LocationUtils.distanceBetween(
            LocationCoordinate(from.latitude!!, from.longitude!!),
            testFenceCenter,
        )
        distanceText = "到腾讯大厦：${distance.toInt()} m（阈值 500m）"
        appendLog("utils.distance", "distance=${distance.toInt()}m")
    }

    private fun onContainsTest() {
        val from = latestLocation
        if (from == null || from.latitude == null || from.longitude == null) {
            bridgeModule.toast("请先执行一次定位")
            return
        }
        val inside = LocationUtils.contains(
            testFenceCenter,
            500.0,
            LocationCoordinate(from.latitude!!, from.longitude!!),
        )
        distanceText = "是否在围栏内：${if (inside) "是" else "否"}"
        appendLog("utils.contains", "inside=$inside")
    }

    // ---------- 设备状态 ----------

    private fun onWatchStatus() {
        if (statusWatching) {
            bridgeModule.toast("已订阅")
            return
        }
        statusWatching = true
        locationModule.watchStatus(locationManagerId) { event ->
            deviceStatusText = "${event.kind.wireName} → ${event.status.wireName}"
            appendLog("status", "kind=${event.kind.wireName} status=${event.status.wireName}")
        }
        deviceStatusText = "已订阅（需先开始连续定位）"
        appendLog("status.watch", "ok")
    }

    // ---------- iOS 专属 ----------

    /** 仅 iOS：请求「使用期间」定位权限。 */
    private fun onRequestIosWhenInUse() {
        locationModule.requestIosWhenInUseAuthorization {
            appendLog("ios.whenInUse", "requested")
            bridgeModule.toast("已请求 iOS 使用期间定位权限")
        }
    }

    /** 仅 iOS：请求「始终」定位权限（后台定位）。 */
    private fun onRequestIosAlways() {
        locationModule.requestIosAlwaysAuthorization(
            onSuccess = {
                appendLog("ios.always", "granted")
                bridgeModule.toast("已请求 iOS 始终定位权限")
            },
            onError = { error ->
                appendLog("ios.always.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 仅 iOS 14+：获取当前系统精度授权状态（full / reduced）。 */
    private fun onGetIosAccuracyAuth() {
        locationModule.getIosAccuracyAuthorization { auth ->
            appendLog("ios.accuracyAuth", "auth=${auth.wireName}")
            bridgeModule.toast("iOS 精度授权：${auth.wireName}")
        }
    }

    /** 仅 iOS 14+：请求临时完全精度；purposeKey 对应 Info.plist 的 NSLocationTemporaryUsageDescriptionDictionary。 */
    private fun onRequestIosTempFull() {
        locationModule.requestIosTemporaryFullAccuracy(
            purposeKey = "location_purpose",
            onResult = { error ->
                if (error == null) {
                    appendLog("ios.tempFull", "granted")
                    bridgeModule.toast("已获得临时完全精度")
                } else {
                    appendLog("ios.tempFull.denied", error)
                    bridgeModule.toast("临时全精度被拒：$error")
                }
            },
            onError = { err ->
                appendLog("ios.tempFull.error", "${err.code.wireName}: ${err.message}")
            },
        )
    }

    /** 仅 iOS：订阅设备朝向（CLHeading），自动启动朝向监听。 */
    private fun onWatchOrientation() {
        if (orientationWatching) {
            bridgeModule.toast("已订阅")
            return
        }
        orientationWatching = true
        locationModule.watchOrientation(locationManagerId) { event ->
            orientationText = "heading=${event.trueHeading.toInt()}°"
            appendLog("ios.orientation", "trueHeading=${event.trueHeading.toInt()}")
        }
        orientationText = "已订阅"
        appendLog("ios.orientation.watch", "ok")
    }

    /** 仅 iOS：关闭系统弹出的朝向校准提示面板。 */
    private fun onDismissHeadingCalibration() {
        locationModule.dismissIosHeadingCalibrationDisplay(
            managerId = locationManagerId,
            onSuccess = { appendLog("ios.dismissCalibration", "ok") },
            onError = { error ->
                appendLog("ios.dismissCalibration.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 仅 iOS：停止设备朝向监听。调用后可重新订阅。 */
    private fun onStopOrientation() {
        if (!orientationWatching) {
            bridgeModule.toast("未在订阅中")
            return
        }
        orientationWatching = false
        locationModule.stopOrientation(locationManagerId)
        orientationText = "已停止"
        appendLog("ios.orientation.stop", "ok")
        bridgeModule.toast("已停止设备朝向")
    }

    /** 仅 iOS：开始监控本实例上已添加的所有围栏（Android 圆形围栏添加即生效，无此概念）。 */
    private fun onStartIosGeofenceMonitoring() {
        locationModule.startGeofenceMonitoring(
            managerId = geofenceManagerId,
            onSuccess = {
                geofenceStatusText = "iOS 围栏监控中"
                appendLog("ios.geofence.start", "ok")
                bridgeModule.toast("已开始 iOS 围栏监控")
            },
            onError = { error ->
                appendLog("ios.geofence.start.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 仅 iOS：停止监控所有围栏。 */
    private fun onStopIosGeofenceMonitoring() {
        locationModule.stopGeofenceMonitoring(
            managerId = geofenceManagerId,
            onSuccess = {
                appendLog("ios.geofence.stop", "ok")
                bridgeModule.toast("已停止 iOS 围栏监控")
            },
            onError = { error ->
                appendLog("ios.geofence.stop.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 仅 iOS：判断最近一次定位点是否落在 test-fence 内。 */
    private fun onIosIsInside() {
        val loc = latestLocation
        if (loc == null || loc.latitude == null || loc.longitude == null) {
            bridgeModule.toast("请先执行一次定位")
            return
        }
        locationModule.isCoordinateInside(
            managerId = geofenceManagerId,
            fenceId = "test-fence",
            coordinate = LocationCoordinate(loc.latitude!!, loc.longitude!!),
            onSuccess = { inside ->
                appendLog("ios.isInside", "test-fence inside=$inside")
                bridgeModule.toast("test-fence 内：$inside")
            },
            onError = { error ->
                appendLog("ios.isInside.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 仅 iOS：获取包含最近一次定位点的所有围栏。 */
    private fun onIosRegionsContaining() {
        val loc = latestLocation
        if (loc == null || loc.latitude == null || loc.longitude == null) {
            bridgeModule.toast("请先执行一次定位")
            return
        }
        locationModule.geofenceRegionsContainingCoordinate(
            managerId = geofenceManagerId,
            coordinate = LocationCoordinate(loc.latitude!!, loc.longitude!!),
            onSuccess = { fences ->
                val ids = if (fences.isEmpty()) "（无）" else fences.joinToString(", ") { it.id }
                appendLog("ios.regionsContaining", "ids=$ids")
                bridgeModule.toast("包含坐标的围栏：$ids")
            },
            onError = { error ->
                appendLog("ios.regionsContaining.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 仅 iOS：设置围栏检测使用的期望定位精度。 */
    private fun onSetIosGeofenceAccuracy() {
        locationModule.setIosGeofenceDesiredAccuracy(
            managerId = geofenceManagerId,
            accuracy = IosDesiredAccuracy.BEST,
            onSuccess = { appendLog("ios.geofenceAccuracy", "best") },
            onError = { error ->
                appendLog("ios.geofenceAccuracy.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 仅 iOS：给本实例的定位 manager 设置附加数据。 */
    private fun onSetIosExtraData() {
        locationModule.setIosExtraData(
            managerId = locationManagerId,
            key = "userId",
            value = "demo_user_001",
            onSuccess = { appendLog("ios.extraData", "ok") },
            onError = { error ->
                appendLog("ios.extraData.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    // ---------- 地理围栏 ----------

    private fun onAddTestGeofence() {
        ensureGeofenceWatching()
        locationModule.addGeofence(
            managerId = geofenceManagerId,
            fence = Geofence.circle(id = "test-fence", center = testFenceCenter, radius = 500.0),
            onSuccess = {
                geofenceStatusText = "已添加 test-fence（500m）"
                appendLog("geofence.add", "id=test-fence")
                bridgeModule.toast("已添加测试围栏")
            },
            onError = { error ->
                geofenceStatusText = "添加失败：${error.code.wireName}"
                appendLog("geofence.add.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    private fun onRemoveAllGeofences() {
        locationModule.removeAllGeofences(geofenceManagerId) {
            geofenceStatusText = "已移除全部围栏"
            allFencesText = "（暂无围栏）"
            appendLog("geofence.removeAll", "ok")
            bridgeModule.toast("已移除全部围栏")
        }
    }

    /** 多边形围栏：以腾讯大厦四周若干点构成的不规则区域。 */
    private fun onAddPolygon() {
        ensureGeofenceWatching()
        val center = testFenceCenter
        val vertices = listOf(
            LocationCoordinate(center.latitude + 0.003, center.longitude - 0.003),
            LocationCoordinate(center.latitude + 0.003, center.longitude + 0.003),
            LocationCoordinate(center.latitude - 0.003, center.longitude + 0.003),
            LocationCoordinate(center.latitude - 0.003, center.longitude - 0.003),
        )
        locationModule.addGeofence(
            managerId = geofenceManagerId,
            fence = Geofence.polygon(id = "test-polygon", vertices = vertices),
            onSuccess = {
                geofenceStatusText = "已添加 test-polygon"
                appendLog("geofence.add.polygon", "id=test-polygon")
                bridgeModule.toast("已添加多边形围栏")
            },
            onError = { error ->
                geofenceStatusText = "多边形添加失败：${error.code.wireName}"
                appendLog("geofence.add.polygon.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 行政区划围栏：按中文名称（如"海淀区"）异步创建。 */
    private fun onAddDistrict() {
        ensureGeofenceWatching()
        locationModule.addGeofence(
            managerId = geofenceManagerId,
            fence = Geofence.district(id = "test-district", keyword = "海淀区"),
            onSuccess = {
                geofenceStatusText = "已添加 test-district（海淀区）"
                appendLog("geofence.add.district", "id=test-district")
                bridgeModule.toast("已添加行政区围栏")
            },
            onError = { error ->
                geofenceStatusText = "行政区添加失败：${error.code.wireName}"
                appendLog("geofence.add.district.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 列举当前围栏管理器上的所有围栏。 */
    private fun onGetAllFences() {
        locationModule.getAllGeofences(
            managerId = geofenceManagerId,
            onSuccess = { fences ->
                allFencesText = if (fences.isEmpty()) {
                    "（暂无围栏）"
                } else {
                    fences.joinToString("\n") { "- ${it.id}（${it.type.wireName}）" }
                }
                appendLog("geofence.getAll", "count=${fences.size}")
            },
            onError = { error ->
                allFencesText = "列举失败：${error.code.wireName}"
                appendLog("geofence.getAll.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 按 id 移除单个围栏。 */
    private fun onRemoveOneFence() {
        locationModule.removeGeofence(
            managerId = geofenceManagerId,
            fenceId = "test-fence",
            onSuccess = {
                geofenceStatusText = "已移除 test-fence"
                appendLog("geofence.remove", "id=test-fence")
                bridgeModule.toast("已移除 test-fence")
            },
            onError = { error ->
                appendLog("geofence.remove.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 以用户当前位置为圆心、半径 500m 添加围栏，用于验证"已在围栏内"场景。 */
    private fun onAddMyLocationFence() {
        ensureGeofenceWatching()
        locationModule.addGeofence(
            managerId = geofenceManagerId,
            fence = Geofence.circle(id = "my-fence", center = myLocationFenceCenter, radius = 500.0),
            onSuccess = {
                geofenceStatusText = "已添加 my-fence（当前位置 500m）"
                appendLog("geofence.add", "id=my-fence")
                bridgeModule.toast("已添加当前位置围栏")
            },
            onError = { error ->
                geofenceStatusText = "添加失败：${error.code.wireName}"
                appendLog("geofence.add.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    private fun onRemoveMyFence() {
        locationModule.removeGeofence(
            managerId = geofenceManagerId,
            fenceId = "my-fence",
            onSuccess = {
                appendLog("geofence.remove", "id=my-fence")
                bridgeModule.toast("已移除 my-fence")
            },
            onError = { error ->
                appendLog("geofence.remove.error", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    /** 订阅一次围栏事件流，进入/离开时更新状态并 toast。 */
    private fun ensureGeofenceWatching() {
        if (geofenceWatching) return
        geofenceWatching = true
        locationModule.watchGeofenceEvents(
            managerId = geofenceManagerId,
            onEvent = { event ->
                geofenceEventCount += 1
                geofenceStatusText = "触发 ${event.transition.wireName}（${event.fenceId}）"
                appendLog("geofence.onEvent", "fenceId=${event.fenceId} transition=${event.transition.wireName}")
                bridgeModule.toast(
                    when (event.transition) {
                        GeofenceTransition.ENTER -> "进入围栏：${event.fenceId}"
                        GeofenceTransition.EXIT -> "离开围栏：${event.fenceId}"
                        GeofenceTransition.DWELL -> "停留围栏：${event.fenceId}"
                    },
                )
            },
            onError = { error ->
                geofenceStatusText = "事件异常：${error.code.wireName}"
                appendLog("geofence.onError", "${error.code.wireName}: ${error.message}")
            },
        )
    }

    // ---------- 工具方法 ----------

    /** 定位前确认权限，未授权则先申请。 */
    private fun ensurePermission(onGranted: () -> Unit) {
        locationModule.checkPermissions { result ->
            val status = result?.optString("status") ?: "unknown"
            permissionStatus = status
            if (status == "authorized") {
                onGranted()
            } else {
                locationModule.requestPermissions { permissionResult ->
                    val next = permissionResult?.optString("status") ?: "unknown"
                    permissionStatus = next
                    if (next == "authorized") {
                        latestErrorText = "无"
                        onGranted()
                    } else {
                        latestErrorText = permissionMessage(next)
                        bridgeModule.toast(permissionMessage(next))
                    }
                }
            }
        }
    }

    private fun updateLocationState(location: Location) {
        latestLocation = location
        latestLocationText = formatLocation(location)
        latestErrorText = "无"
    }

    private fun clearLocationState() {
        latestLocation = null
        latestLocationText = "暂无定位结果"
        latestErrorText = "无"
        continuousCount = 0
        continuousStatusText = "未开始"
        poiText = "（请先执行 POI 级别定位）"
        distanceText = "（先定位再用坐标工具）"
    }

    private fun formatLocation(location: Location): String {
        return buildString {
            append("lat=${location.latitude ?: "--"}")
            append("\nlng=${location.longitude ?: "--"}")
            append("\naccuracy=${location.accuracy ?: "--"}")
            append("\nsource=${location.source.wireName}")
            append("\ntime=${location.time ?: "--"}")
            val addr = location.geoAddress
            if (addr == null) {
                append("\n地址：无（requestLevel 需 >= adminArea）")
            } else {
                append("\n${addr.province ?: "--"} ${addr.city ?: "--"} ${addr.district ?: "--"}")
                append("\n${addr.street ?: "--"} ${addr.streetNo ?: "--"}")
                append("\n${addr.name ?: "--"} ${addr.address ?: "--"}")
            }
        }
    }

    private fun permissionMessage(status: String): String {
        return when (status) {
            "denied" -> "定位权限已拒绝，请允许后再试"
            "restricted" -> "定位权限不可用，请到系统设置检查"
            else -> "请先允许定位权限"
        }
    }

    private fun appendLog(tag: String, content: String) {
        logs.add(0, LocationLogItem(tag, content))
        while (logs.size > 60) {
            logs.removeAt(logs.size - 1)
        }
    }

    internal data class LocationLogItem(val tag: String, val content: String)
}

private fun String.maskKey(): String {
    if (isBlank()) return ""
    if (length <= 8) return this
    return take(4) + "***" + takeLast(4)
}

private fun JSONObject?.pretty(): String = this?.toString() ?: "null"

private fun ViewContainer<*, *>.InfoText(text: String) {
    Text {
        attr {
            fontSize(13f)
            color(Color(0xFF333333))
            marginBottom(6f)
            this.text(text)
        }
    }
}

// 函数式重载：在 reactive 的 attr 闭包内读取 observable，从而建立响应式依赖、随状态刷新。
private fun ViewContainer<*, *>.InfoText(dynamic: () -> String) {
    Text {
        attr {
            fontSize(13f)
            color(Color(0xFF333333))
            marginBottom(6f)
            text(dynamic())
        }
    }
}

private fun ViewContainer<*, *>.SectionCard(title: String, children: ViewContainer<*, *>.() -> Unit) {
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
                fontSize(15f)
                fontWeightSemiBold()
                color(Color(0xFF111111))
                marginBottom(8f)
                text(title)
            }
        }
        children()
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
            event { click { leftClick() } }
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
            event { click { rightClick() } }
        }
    }
}

private fun ViewContainer<*, *>.Divider() {
    View {
        attr {
            height(0.5f)
            marginTop(6f)
            backgroundColor(Color(0xFFEEEEEE))
        }
    }
}