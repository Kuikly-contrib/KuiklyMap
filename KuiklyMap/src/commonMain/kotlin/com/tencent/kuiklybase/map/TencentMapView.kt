package com.tencent.kuiklybase.map

import com.tencent.kuikly.core.base.Attr
import com.tencent.kuikly.core.base.DeclarativeBaseView
import com.tencent.kuikly.core.base.ViewContainer
import com.tencent.kuikly.core.base.event.Event
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject

class TencentMapView : DeclarativeBaseView<TencentMapAttr, TencentMapEvent>() {

    override fun createAttr(): TencentMapAttr = TencentMapAttr()

    override fun createEvent(): TencentMapEvent = TencentMapEvent()

    override fun viewName(): String = VIEW_NAME

    fun moveCamera(latitude: Double, longitude: Double, zoom: Float? = null) {
        val params = JSONObject().apply {
            put("latitude", latitude)
            put("longitude", longitude)
            zoom?.also { put("zoom", it.toDouble()) }
        }
        performTaskWhenRenderViewDidLoad {
            renderView?.callMethod("moveCamera", params.toString())
        }
    }

    companion object {
        const val VIEW_NAME = "KRMapView"
    }
}

class TencentMapAttr : Attr() {

    fun center(latitude: Double, longitude: Double): TencentMapAttr {
        "centerLatitude" with latitude
        "centerLongitude" with longitude
        return this
    }

    fun zoom(zoom: Float): TencentMapAttr {
        "zoom" with zoom.toDouble()
        return this
    }

    fun showsUserLocation(enabled: Boolean): TencentMapAttr {
        "showsUserLocation" with enabled
        return this
    }

    fun followUserLocation(enabled: Boolean): TencentMapAttr {
        "followUserLocation" with enabled
        return this
    }

    fun myLocationButtonEnabled(enabled: Boolean): TencentMapAttr {
        "myLocationButtonEnabled" with enabled
        return this
    }

    fun showsBuildings(enabled: Boolean): TencentMapAttr {
        "showsBuildings" with enabled
        return this
    }

    fun showsBuilding3d(enabled: Boolean): TencentMapAttr {
        "showsBuilding3d" with enabled
        return this
    }

    fun showsPoi(enabled: Boolean): TencentMapAttr {
        "showsPoi" with enabled
        return this
    }

    fun showsTraffic(enabled: Boolean): TencentMapAttr {
        "showsTraffic" with enabled
        return this
    }

    fun scrollGesturesEnabled(enabled: Boolean): TencentMapAttr {
        "scrollGesturesEnabled" with enabled
        return this
    }

    fun zoomGesturesEnabled(enabled: Boolean): TencentMapAttr {
        "zoomGesturesEnabled" with enabled
        return this
    }

    fun rotateGesturesEnabled(enabled: Boolean): TencentMapAttr {
        "rotateGesturesEnabled" with enabled
        return this
    }

    fun tiltGesturesEnabled(enabled: Boolean): TencentMapAttr {
        "tiltGesturesEnabled" with enabled
        return this
    }

    fun allGesturesEnabled(enabled: Boolean): TencentMapAttr {
        "allGesturesEnabled" with enabled
        return this
    }
}

class TencentMapEvent : Event() {

    fun mapReady(handler: () -> Unit) {
        register(MAP_READY) {
            handler()
        }
    }

    fun mapLoaded(handler: () -> Unit) {
        register(MAP_LOADED) {
            handler()
        }
    }

    fun mapClick(handler: (MapClickParams) -> Unit) {
        register(MAP_CLICK) {
            handler(MapClickParams.decode(it))
        }
    }

    fun mapLongClick(handler: (MapClickParams) -> Unit) {
        register(MAP_LONG_CLICK) {
            handler(MapClickParams.decode(it))
        }
    }

    fun mapPoiClick(handler: (MapPoiClickParams) -> Unit) {
        register(MAP_POI_CLICK) {
            handler(MapPoiClickParams.decode(it))
        }
    }

    fun cameraChange(handler: (MapCameraChangeParams) -> Unit) {
        register(CAMERA_CHANGE) {
            handler(MapCameraChangeParams.decode(it))
        }
    }

    fun cameraChangeFinished(handler: (MapCameraChangeParams) -> Unit) {
        register(CAMERA_CHANGE_FINISHED) {
            handler(MapCameraChangeParams.decode(it))
        }
    }

    fun locationChanged(handler: (MapLocationChangedParams) -> Unit) {
        register(LOCATION_CHANGED) {
            handler(MapLocationChangedParams.decode(it))
        }
    }

    fun locationError(handler: (MapLocationErrorParams) -> Unit) {
        register(LOCATION_ERROR) {
            handler(MapLocationErrorParams.decode(it))
        }
    }

    companion object {
        const val MAP_READY = "mapReady"
        const val MAP_LOADED = "mapLoaded"
        const val MAP_CLICK = "mapClick"
        const val MAP_LONG_CLICK = "mapLongClick"
        const val MAP_POI_CLICK = "mapPoiClick"
        const val CAMERA_CHANGE = "cameraChange"
        const val CAMERA_CHANGE_FINISHED = "cameraChangeFinished"
        const val LOCATION_CHANGED = "locationChanged"
        const val LOCATION_ERROR = "locationError"
    }
}

data class MapClickParams(
    val latitude: Double,
    val longitude: Double,
) {
    companion object {
        fun decode(params: Any?): MapClickParams {
            return MapClickParams(
                latitude = params.doubleValue("latitude"),
                longitude = params.doubleValue("longitude"),
            )
        }
    }
}

data class MapPoiClickParams(
    val latitude: Double,
    val longitude: Double,
    val name: String,
    val poiId: String,
) {
    companion object {
        fun decode(params: Any?): MapPoiClickParams {
            return MapPoiClickParams(
                latitude = params.doubleValue("latitude"),
                longitude = params.doubleValue("longitude"),
                name = params.stringValue("name"),
                poiId = params.stringValue("poiId"),
            )
        }
    }
}

data class MapCameraChangeParams(
    val latitude: Double,
    val longitude: Double,
    val zoom: Float,
    val tilt: Float,
    val bearing: Float,
    val reason: String,
) {
    companion object {
        fun decode(params: Any?): MapCameraChangeParams {
            return MapCameraChangeParams(
                latitude = params.doubleValue("latitude"),
                longitude = params.doubleValue("longitude"),
                zoom = params.doubleValue("zoom").toFloat(),
                tilt = params.doubleValue("tilt").toFloat(),
                bearing = params.doubleValue("bearing").toFloat(),
                reason = params.stringValue("reason"),
            )
        }
    }
}

data class MapLocationChangedParams(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Double,
    val provider: String,
) {
    companion object {
        fun decode(params: Any?): MapLocationChangedParams {
            return MapLocationChangedParams(
                latitude = params.doubleValue("latitude"),
                longitude = params.doubleValue("longitude"),
                accuracy = params.doubleValue("accuracy"),
                provider = params.stringValue("provider"),
            )
        }
    }
}

data class MapLocationErrorParams(
    val code: Int,
    val message: String,
) {
    companion object {
        fun decode(params: Any?): MapLocationErrorParams {
            return MapLocationErrorParams(
                code = params.intValue("code", -1),
                message = params.stringValue("message"),
            )
        }
    }
}

private fun Any?.doubleValue(key: String): Double {
    return when (this) {
        is JSONObject -> optDouble(key, 0.0)
        is Map<*, *> -> (this[key] as? Number)?.toDouble() ?: 0.0
        else -> 0.0
    }
}

private fun Any?.intValue(key: String, defaultValue: Int = 0): Int {
    return when (this) {
        is JSONObject -> optInt(key, defaultValue)
        is Map<*, *> -> (this[key] as? Number)?.toInt() ?: defaultValue
        else -> defaultValue
    }
}

private fun Any?.stringValue(key: String): String {
    return when (this) {
        is JSONObject -> optString(key, "")
        is Map<*, *> -> this[key] as? String ?: ""
        else -> ""
    }
}

fun ViewContainer<*, *>.TencentMap(init: TencentMapView.() -> Unit) {
    addChild(TencentMapView(), init)
}
