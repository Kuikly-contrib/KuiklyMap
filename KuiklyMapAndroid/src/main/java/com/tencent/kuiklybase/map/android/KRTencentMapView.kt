package com.tencent.kuiklybase.map.android

import android.content.Context
import android.location.Location
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import com.tencent.map.geolocation.TencentLocation
import com.tencent.map.geolocation.TencentLocationListener
import com.tencent.map.geolocation.TencentLocationManager
import com.tencent.map.geolocation.TencentLocationRequest
import com.tencent.tencentmap.mapsdk.maps.CameraUpdateFactory
import com.tencent.tencentmap.mapsdk.maps.LocationSource
import com.tencent.tencentmap.mapsdk.maps.TencentMap
import com.tencent.tencentmap.mapsdk.maps.TencentMapInitializer
import com.tencent.tencentmap.mapsdk.maps.TextureMapView
import com.tencent.tencentmap.mapsdk.maps.model.LatLng
import com.tencent.tencentmap.mapsdk.maps.model.MyLocationConfig
import com.tencent.tencentmap.mapsdk.maps.model.MyLocationStyle
import com.tencent.kuikly.core.render.android.export.IKuiklyRenderViewExport
import com.tencent.kuikly.core.render.android.export.KuiklyRenderCallback
import org.json.JSONObject

class KRTencentMapView(context: Context) : FrameLayout(context), IKuiklyRenderViewExport,
    LocationSource {

    private val appContext = context.applicationContext
    private val mapView = TextureMapView(context)

    // 腾讯地图在没有 attach 到 window 前 getMap() 可能返回 null，
    // 因此 tencentMap 延迟到 onAttachedToWindow 之后再初始化。
    private var tencentMap: TencentMap? = null
    private var mapInitialized = false

    private var centerLatitude: Double? = null
    private var centerLongitude: Double? = null
    private var zoom: Float = DEFAULT_ZOOM
    private var showsUserLocation = false
    private var followUserLocation = false
    private var myLocationButtonEnabled = true
    private var showsBuildings: Boolean? = null
    private var showsBuilding3d: Boolean? = null
    private var showsPoi: Boolean? = null
    private var showsTraffic: Boolean? = null
    private var scrollGesturesEnabled: Boolean? = null
    private var zoomGesturesEnabled: Boolean? = null
    private var rotateGesturesEnabled: Boolean? = null
    private var tiltGesturesEnabled: Boolean? = null
    private var allGesturesEnabled: Boolean? = null

    private var mapReadyCallback: KuiklyRenderCallback? = null
    private var mapLoadedCallback: KuiklyRenderCallback? = null
    private var mapClickCallback: KuiklyRenderCallback? = null
    private var mapLongClickCallback: KuiklyRenderCallback? = null
    private var mapPoiClickCallback: KuiklyRenderCallback? = null
    private var cameraChangeCallback: KuiklyRenderCallback? = null
    private var cameraChangeFinishedCallback: KuiklyRenderCallback? = null
    private var locationChangedCallback: KuiklyRenderCallback? = null
    private var locationErrorCallback: KuiklyRenderCallback? = null
    private var mapReadyDispatched = false

    private var locationChangedListener: LocationSource.OnLocationChangedListener? = null
    private var locationUpdatesStarted = false
    private val tencentLocationManager: TencentLocationManager by lazy {
        TencentLocationManager.getInstance(appContext)
    }
    private val mapLocationListener = object : TencentLocationListener {
        override fun onLocationChanged(location: TencentLocation?, error: Int, reason: String?) {
            if (error == TencentLocation.ERROR_OK && location != null) {
                dispatchMapLocation(location)
            } else {
                locationErrorCallback?.invoke(
                    mapOf(
                        "code" to error,
                        "message" to (reason ?: "location failed"),
                    ),
                )
            }
        }

        override fun onStatusUpdate(name: String?, status: Int, desc: String?) = Unit
    }

    init {
        clipChildren = true
        clipToPadding = true
        mapView.setOpaque(false)
        addView(
            mapView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    private fun setupMap() {
        val map = tencentMap ?: return
        map.uiSettings.setMyLocationButtonEnabled(myLocationButtonEnabled)
        map.setMyLocationConfig(
            MyLocationConfig.newBuilder()
                .setLocationSource(this)
                .setMyLocationEnabled(true)
                .setMyLocationEnabled(showsUserLocation)
                .build(),
        )
        bindMapListeners(map)
        applyLocationStyle()
        applyDisplayOptions()
        applyGestureOptions()
        applyCameraCenterIfNeeded()
        mapInitialized = true
        dispatchMapReady()
    }

    override fun setProp(propKey: String, propValue: Any): Boolean {
        return when (propKey) {
            "centerLatitude" -> {
                centerLatitude = (propValue as? Number)?.toDouble()
                applyCameraCenterIfNeeded()
                true
            }
            "centerLongitude" -> {
                centerLongitude = (propValue as? Number)?.toDouble()
                applyCameraCenterIfNeeded()
                true
            }
            "zoom" -> {
                zoom = (propValue as? Number)?.toFloat() ?: DEFAULT_ZOOM
                applyCameraCenterIfNeeded()
                true
            }
            "showsUserLocation" -> {
                showsUserLocation = propValue as? Boolean ?: false
                applyLocationConfig()
                true
            }
            "followUserLocation" -> {
                followUserLocation = propValue as? Boolean ?: false
                applyLocationStyle()
                true
            }
            "myLocationButtonEnabled" -> {
                myLocationButtonEnabled = propValue as? Boolean ?: true
                tencentMap?.uiSettings?.setMyLocationButtonEnabled(myLocationButtonEnabled)
                true
            }
            "showsBuildings" -> {
                showsBuildings = propValue as? Boolean
                applyDisplayOptions()
                true
            }
            "showsBuilding3d" -> {
                showsBuilding3d = propValue as? Boolean
                applyDisplayOptions()
                true
            }
            "showsPoi" -> {
                showsPoi = propValue as? Boolean
                applyDisplayOptions()
                true
            }
            "showsTraffic" -> {
                showsTraffic = propValue as? Boolean
                applyDisplayOptions()
                true
            }
            "scrollGesturesEnabled" -> {
                scrollGesturesEnabled = propValue as? Boolean
                applyGestureOptions()
                true
            }
            "zoomGesturesEnabled" -> {
                zoomGesturesEnabled = propValue as? Boolean
                applyGestureOptions()
                true
            }
            "rotateGesturesEnabled" -> {
                rotateGesturesEnabled = propValue as? Boolean
                applyGestureOptions()
                true
            }
            "tiltGesturesEnabled" -> {
                tiltGesturesEnabled = propValue as? Boolean
                applyGestureOptions()
                true
            }
            "allGesturesEnabled" -> {
                allGesturesEnabled = propValue as? Boolean
                applyGestureOptions()
                true
            }
            "mapReady" -> {
                mapReadyCallback = propValue as? KuiklyRenderCallback
                dispatchMapReady()
                true
            }
            "mapLoaded" -> {
                mapLoadedCallback = propValue as? KuiklyRenderCallback
                true
            }
            "mapClick" -> {
                mapClickCallback = propValue as? KuiklyRenderCallback
                true
            }
            "mapLongClick" -> {
                mapLongClickCallback = propValue as? KuiklyRenderCallback
                true
            }
            "mapPoiClick" -> {
                mapPoiClickCallback = propValue as? KuiklyRenderCallback
                true
            }
            "cameraChange" -> {
                cameraChangeCallback = propValue as? KuiklyRenderCallback
                true
            }
            "cameraChangeFinished" -> {
                cameraChangeFinishedCallback = propValue as? KuiklyRenderCallback
                true
            }
            "locationChanged" -> {
                locationChangedCallback = propValue as? KuiklyRenderCallback
                true
            }
            "locationError" -> {
                locationErrorCallback = propValue as? KuiklyRenderCallback
                true
            }
            else -> super<IKuiklyRenderViewExport>.setProp(propKey, propValue)
        }
    }

    override fun call(method: String, params: String?, callback: KuiklyRenderCallback?): Any? {
        return when (method) {
            "moveCamera" -> {
                val json = parseJson(params)
                val latitude = json.optDouble("latitude", Double.NaN)
                val longitude = json.optDouble("longitude", Double.NaN)
                if (!latitude.isNaN() && !longitude.isNaN()) {
                    val zoomValue = if (json.has("zoom")) json.optDouble("zoom", zoom.toDouble()).toFloat() else zoom
                    moveCamera(latitude, longitude, zoomValue)
                }
                null
            }
            else -> super<IKuiklyRenderViewExport>.call(method, params, callback)
        }
    }

    private fun moveCamera(latitude: Double, longitude: Double, zoomValue: Float) {
        centerLatitude = latitude
        centerLongitude = longitude
        zoom = zoomValue
        val latLng = LatLng(latitude, longitude)
        tencentMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoomValue))
    }

    private fun applyCameraCenterIfNeeded() {
        val map = tencentMap ?: return
        val latitude = centerLatitude ?: return
        val longitude = centerLongitude ?: return
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(latitude, longitude), zoom))
    }

    private fun applyLocationConfig() {
        val map = tencentMap ?: return
        map.setMyLocationConfig(
            MyLocationConfig.newBuilder(map.myLocationConfig)
                .setLocationSource(this)
                .setMyLocationEnabled(showsUserLocation)
                .build(),
        )
        applyLocationStyle()
        if (showsUserLocation) {
            startLocationUpdatesIfNeeded()
        } else {
            stopLocationUpdates()
        }
    }

    private fun applyLocationStyle() {
        val map = tencentMap ?: return
        val locationStyle = MyLocationStyle().apply {
            myLocationType(
                if (followUserLocation) {
                    MyLocationStyle.LOCATION_TYPE_LOCATION_ROTATE
                } else {
                    MyLocationStyle.LOCATION_TYPE_LOCATION_ROTATE_NO_CENTER
                },
            )
        }
        map.setMyLocationConfig(
            MyLocationConfig.newBuilder(map.myLocationConfig)
                .setMyLocationStyle(locationStyle)
                .build(),
        )
    }

    private fun applyDisplayOptions() {
        val map = tencentMap ?: return
        showsBuildings?.also {
            map.showBuilding(it)
            map.setBuildingEnable(it)
        }
        showsBuilding3d?.also {
            map.setBuilding3dEffectEnable(it)
        }
        showsPoi?.also {
            map.setPoisEnabled(it)
        }
        showsTraffic?.also {
            map.setTrafficEnabled(it)
        }
    }

    private fun applyGestureOptions() {
        val uiSettings = tencentMap?.uiSettings ?: return
        allGesturesEnabled?.also { uiSettings.setAllGesturesEnabled(it) }
        scrollGesturesEnabled?.also { uiSettings.setScrollGesturesEnabled(it) }
        zoomGesturesEnabled?.also { uiSettings.setZoomGesturesEnabled(it) }
        rotateGesturesEnabled?.also { uiSettings.setRotateGesturesEnabled(it) }
        tiltGesturesEnabled?.also { uiSettings.setTiltGesturesEnabled(it) }
    }

    private fun bindMapListeners(map: TencentMap) {
        map.setOnMapLoadedCallback {
            mapLoadedCallback?.invoke(null)
        }
        map.setOnMapClickListener { latLng ->
            mapClickCallback?.invoke(latLngParams(latLng))
        }
        map.setOnMapLongClickListener { latLng ->
            mapLongClickCallback?.invoke(latLngParams(latLng))
        }
        map.setOnMapPoiClickListener { poi ->
            mapPoiClickCallback?.invoke(
                mapOf(
                    "latitude" to poi.latitude,
                    "longitude" to poi.longitude,
                    "name" to (poi.name ?: ""),
                    "poiId" to (poi.poiId ?: ""),
                ),
            )
        }
        map.setOnCameraChangeListener(object : TencentMap.OnCameraChangeListener {
            override fun onCameraChange(cameraPosition: com.tencent.tencentmap.mapsdk.maps.model.CameraPosition) {
                cameraChangeCallback?.invoke(cameraPositionParams(cameraPosition))
            }

            override fun onCameraChangeFinished(cameraPosition: com.tencent.tencentmap.mapsdk.maps.model.CameraPosition) {
                cameraChangeFinishedCallback?.invoke(cameraPositionParams(cameraPosition))
            }
        })
    }

    private fun latLngParams(latLng: LatLng): Map<String, Double> {
        return mapOf(
            "latitude" to latLng.latitude,
            "longitude" to latLng.longitude,
        )
    }

    private fun cameraPositionParams(cameraPosition: com.tencent.tencentmap.mapsdk.maps.model.CameraPosition): Map<String, Any> {
        return mapOf(
            "latitude" to cameraPosition.target.latitude,
            "longitude" to cameraPosition.target.longitude,
            "zoom" to cameraPosition.zoom.toDouble(),
            "tilt" to cameraPosition.tilt.toDouble(),
            "bearing" to cameraPosition.bearing.toDouble(),
            "reason" to (cameraPosition.changedReason ?: ""),
        )
    }

    private fun dispatchMapReady() {
        if (mapReadyDispatched) {
            mapReadyCallback?.invoke(null)
            return
        }
        mapReadyDispatched = true
        mapReadyCallback?.invoke(null)
    }

    override fun activate(listener: LocationSource.OnLocationChangedListener?) {
        locationChangedListener = listener
        if (showsUserLocation) {
            startLocationUpdatesIfNeeded()
        }
    }

    override fun deactivate() {
        locationChangedListener = null
        stopLocationUpdates()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (tencentMap == null) {
            tencentMap = mapView.map
        }
        mapView.onStart()
        mapView.onResume()
        if (!mapInitialized) {
            setupMap()
        } else {
            dispatchMapReady()
        }
    }

    override fun onDetachedFromWindow() {
        runCatching { mapView.onPause() }
        runCatching { mapView.onStop() }
        stopLocationUpdates()
        deactivate()
        super.onDetachedFromWindow()
    }

    override fun onDestroy() {
        deactivate()
        stopLocationUpdates()
        runCatching { mapView.onPause() }
        runCatching { mapView.onStop() }
        runCatching { mapView.onDestroy() }
        super<IKuiklyRenderViewExport>.onDestroy()
    }

    override fun view(): View = this

    private fun startLocationUpdatesIfNeeded() {
        if (locationUpdatesStarted) return

        val request = TencentLocationRequest.create().apply {
            setInterval(1000)
            setRequestLevel(TencentLocationRequest.REQUEST_LEVEL_ADMIN_AREA)
            setAllowDirection(true)
        }

        val ret = runCatching {
            tencentLocationManager.requestLocationUpdates(request, mapLocationListener, Looper.getMainLooper())
        }.getOrElse {
            locationErrorCallback?.invoke(
                mapOf(
                    "code" to -1,
                    "message" to (it.message ?: "start location failed"),
                ),
            )
            return
        }

        if (ret == 0) {
            locationUpdatesStarted = true
        } else {
            locationErrorCallback?.invoke(
                mapOf(
                    "code" to ret,
                    "message" to "requestLocationUpdates returned $ret",
                ),
            )
        }
    }

    private fun stopLocationUpdates() {
        if (!locationUpdatesStarted) return
        runCatching { tencentLocationManager.removeUpdates(mapLocationListener) }
        locationUpdatesStarted = false
    }

    private fun dispatchMapLocation(location: TencentLocation) {
        val androidLocation = Location(location.provider ?: "tencent").apply {
            latitude = location.latitude
            longitude = location.longitude
            accuracy = location.accuracy.toFloat()
            altitude = location.altitude
            speed = location.speed.toFloat()
            time = location.time
            bearing = preferredBearing(location)
        }
        locationChangedListener?.onLocationChanged(androidLocation)
        locationChangedCallback?.invoke(
            mapOf(
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "accuracy" to location.accuracy.toDouble(),
                "provider" to (location.provider ?: "native"),
            ),
        )
    }

    private fun preferredBearing(location: TencentLocation): Float {
        val sensorDirection = location.direction.toFloat()
        if (sensorDirection != 0f) {
            return sensorDirection
        }
        return location.bearing.toFloat()
    }

    private fun parseJson(params: String?): JSONObject {
        return try {
            JSONObject(params ?: "{}")
        } catch (_: Throwable) {
            JSONObject()
        }
    }

    companion object {
        const val VIEW_NAME = "KRMapView"

        private const val DEFAULT_ZOOM = 16f
    }
}