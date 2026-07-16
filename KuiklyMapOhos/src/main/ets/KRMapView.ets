import { KRAny, KRRecord, KuiklyRenderBaseView, KuiklyRenderCallback } from '@kuikly-open/render';
import { ComponentContent } from '@kit.ArkUI';
import { BusinessError } from '@ohos.base';
import {
  LatLng,
  LocationInfo,
  MapComponent,
  MapController,
  MapEvent,
  OnCameraChangeListener,
  OnRegionChangeListener,
} from '@tencentmap/map';
import {
  TencentLocation,
  TencentLocationConstant,
  TencentLocationError,
  TencentLocationManager,
  TencentLocationRequest,
} from '@tencentmap/location_sdk';

const DEFAULT_ZOOM = 16;


const PROP_CENTER_LATITUDE = 'centerLatitude';
const PROP_CENTER_LONGITUDE = 'centerLongitude';
const PROP_ZOOM = 'zoom';
const PROP_SHOWS_USER_LOCATION = 'showsUserLocation';
const PROP_FOLLOW_USER_LOCATION = 'followUserLocation';
const PROP_MY_LOCATION_BUTTON_ENABLED = 'myLocationButtonEnabled';
const PROP_SHOWS_BUILDINGS = 'showsBuildings';
const PROP_SHOWS_BUILDING_3D = 'showsBuilding3d';
const PROP_SHOWS_POI = 'showsPoi';
const PROP_SHOWS_TRAFFIC = 'showsTraffic';
const PROP_SCROLL_GESTURES_ENABLED = 'scrollGesturesEnabled';
const PROP_ZOOM_GESTURES_ENABLED = 'zoomGesturesEnabled';
const PROP_ROTATE_GESTURES_ENABLED = 'rotateGesturesEnabled';
const PROP_TILT_GESTURES_ENABLED = 'tiltGesturesEnabled';
const PROP_ALL_GESTURES_ENABLED = 'allGesturesEnabled';

const EVENT_MAP_READY = 'mapReady';
const EVENT_MAP_LOADED = 'mapLoaded';
const EVENT_MAP_CLICK = 'mapClick';
const EVENT_MAP_LONG_CLICK = 'mapLongClick';
const EVENT_MAP_POI_CLICK = 'mapPoiClick';
const EVENT_CAMERA_CHANGE = 'cameraChange';
const EVENT_CAMERA_CHANGE_FINISHED = 'cameraChangeFinished';
const EVENT_LOCATION_CHANGED = 'locationChanged';
const EVENT_LOCATION_ERROR = 'locationError';

function parseRecord(params: KRAny): Record<string, KRAny> {
  if (typeof params === 'string') {
    try {
      return JSON.parse(params) as Record<string, KRAny>;
    } catch (_e) {
      return {};
    }
  }
  if (typeof params === 'object' && !Array.isArray(params) && params !== null) {
    return params as Record<string, KRAny>;
  }
  return {};
}

function readNumber(record: Record<string, KRAny> | undefined, key: string): number | undefined {
  if (!record) {
    return undefined;
  }
  const value = record[key];
  if (typeof value === 'number') {
    return value;
  }
  if (typeof value === 'string' && value.length > 0) {
    const parsed = Number(value);
    return Number.isNaN(parsed) ? undefined : parsed;
  }
  return undefined;
}

function readString(record: Record<string, KRAny> | undefined, key: string): string {
  if (!record) {
    return '';
  }
  const value = record[key];
  return typeof value === 'string' ? value : '';
}

function readBoolean(value: KRAny, defaultValue: boolean): boolean {
  if (typeof value === 'boolean') {
    return value;
  }
  if (typeof value === 'number') {
    return value !== 0;
  }
  if (typeof value === 'string') {
    return value === 'true' || value === '1';
  }
  return defaultValue;
}

function sourceToProvider(source: TencentLocationConstant.LocationSource | undefined): string {
  switch (source) {
    case TencentLocationConstant.LocationSource.GNSS:
    case TencentLocationConstant.LocationSource.RTK:
      return 'gps';
    case TencentLocationConstant.LocationSource.NETWORK:
    case TencentLocationConstant.LocationSource.INDOOR:
      return 'network';
    default:
      return 'native';
  }
}

interface OptionalMapLongClickController {
  addMapLongClickListener?: (listener: (event: KRAny) => void) => void;
  addOnMapLongClickListener?: (listener: (event: KRAny) => void) => void;
}

interface OptionalMapPoiClickController {
  addMapPoiClickListener?: (listener: (event: KRAny) => void) => void;
  addPoiClickListener?: (listener: (event: KRAny) => void) => void;
  addAnnotationClickListener?: (listener: (event: KRAny) => void) => void;
}

@Observed
export class KRMapView extends KuiklyRenderBaseView {
  static readonly VIEW_NAME = 'KRMapView';

  private mapController?: MapController;
  private locationManager?: TencentLocationManager;
  private locationStarted: boolean = false;
  private mapReadyDispatched: boolean = false;
  private mapLoadedDispatched: boolean = false;
  private listenersBound: boolean = false;
  private lastCameraReason: string = 'api';

  private centerLatitude?: number;
  private centerLongitude?: number;
  private zoom: number = DEFAULT_ZOOM;
  private showsUserLocation: boolean = false;
  private followUserLocation: boolean = false;
  private myLocationButtonEnabled: boolean = true;
  private showsBuildings?: boolean;
  private showsBuilding3d?: boolean;
  private showsPoi?: boolean;
  private showsTraffic?: boolean;
  private scrollGesturesEnabled?: boolean;
  private zoomGesturesEnabled?: boolean;
  private rotateGesturesEnabled?: boolean;
  private tiltGesturesEnabled?: boolean;
  private allGesturesEnabled?: boolean;

  private mapReadyCallback: KuiklyRenderCallback | null = null;
  private mapLoadedCallback: KuiklyRenderCallback | null = null;
  private mapClickCallback: KuiklyRenderCallback | null = null;
  private mapLongClickCallback: KuiklyRenderCallback | null = null;
  private mapPoiClickCallback: KuiklyRenderCallback | null = null;
  private cameraChangeCallback: KuiklyRenderCallback | null = null;
  private cameraChangeFinishedCallback: KuiklyRenderCallback | null = null;
  private locationChangedCallback: KuiklyRenderCallback | null = null;
  private locationErrorCallback: KuiklyRenderCallback | null = null;

  private readonly cameraChangeListener: OnCameraChangeListener = {
    onCameraChange: () => {
      const callback = this.cameraChangeCallback;
      if (callback) {
        callback(this.cameraPayload());
      }
    },
    onCameraChangeFinish: () => {
      this.dispatchMapLoaded();
      const callback = this.cameraChangeFinishedCallback;
      if (callback) {
        callback(this.cameraPayload());
      }
    },
  };

  private readonly regionChangeListener: OnRegionChangeListener = {
    onRegionWillChangeAnimated: (_animated: boolean, bGesture: boolean) => {
      this.lastCameraReason = bGesture ? 'gesture' : 'api';
    },
    onRegionDidChangeAnimated: (_animated: boolean, bGesture: boolean) => {
      this.lastCameraReason = bGesture ? 'gesture' : 'api';
      this.dispatchMapLoaded();
    },
  };

  private readonly mapClickListener = (event: MapEvent) => {
    const callback = this.mapClickCallback;
    if (callback) {
      callback(this.pointPayload(event.position as KRAny));
    }
  };

  private readonly mapLongClickListener = (event: KRAny) => {
    const callback = this.mapLongClickCallback;
    if (callback) {
      const record = this.asRecord(event);
      const position = record['position'] as KRAny;
      callback(this.pointPayload(position));
    }
  };

  private readonly mapPoiClickListener = (event: KRAny) => {
    const callback = this.mapPoiClickCallback;
    if (callback) {
      callback(this.poiPayload(event));
    }
  };

  readonly mapOnReady = (err: BusinessError, mapController: MapController) => {
    if (err && err.code) {
      console.error(`[KRMapView] mapOnReady error: code=${err.code}, message=${err.message ?? 'map ready failed'}`);
      this.dispatchLocationError(err.code, err.message ?? 'map ready failed');
      return;
    }
    console.info('[KRMapView] mapOnReady success, mapController=', JSON.stringify(typeof mapController));
    this.mapController = mapController;
    this.bindMapListeners();
    this.applyAllProps();
    this.dispatchMapReady();
    this.dispatchMapLoaded();
  };

  createArkUIView(): ComponentContent<KuiklyRenderBaseView> {
    const uiContext = this.getUIContext() as UIContext;
    return new ComponentContent<KuiklyRenderBaseView>(
      uiContext,
      wrapBuilder<[KuiklyRenderBaseView]>(createKRMapView),
      this,
    );
  }

  setProp(propKey: string, propValue: KRAny | KuiklyRenderCallback): boolean {
    switch (propKey) {
      case PROP_CENTER_LATITUDE:
        this.centerLatitude = this.toNumber(propValue);
        this.applyCameraCenterIfNeeded(false);
        return true;
      case PROP_CENTER_LONGITUDE:
        this.centerLongitude = this.toNumber(propValue);
        this.applyCameraCenterIfNeeded(false);
        return true;
      case PROP_ZOOM:
        this.zoom = this.toNumber(propValue) ?? DEFAULT_ZOOM;
        this.applyZoom(false);
        this.applyCameraCenterIfNeeded(false);
        return true;
      case PROP_SHOWS_USER_LOCATION:
        this.showsUserLocation = readBoolean(propValue, false);
        this.applyLocationConfig();
        return true;
      case PROP_FOLLOW_USER_LOCATION:
        this.followUserLocation = readBoolean(propValue, false);
        this.applyLocationConfig();
        return true;
      case PROP_MY_LOCATION_BUTTON_ENABLED:
        this.myLocationButtonEnabled = readBoolean(propValue, true);
        this.applyLocationConfig();
        return true;
      case PROP_SHOWS_BUILDINGS:
        this.showsBuildings = readBoolean(propValue, false);
        this.applyDisplayOptions();
        return true;
      case PROP_SHOWS_BUILDING_3D:
        this.showsBuilding3d = readBoolean(propValue, false);
        this.applyDisplayOptions();
        return true;
      case PROP_SHOWS_POI:
        this.showsPoi = readBoolean(propValue, false);
        this.applyDisplayOptions();
        return true;
      case PROP_SHOWS_TRAFFIC:
        this.showsTraffic = readBoolean(propValue, false);
        this.applyDisplayOptions();
        return true;
      case PROP_SCROLL_GESTURES_ENABLED:
        this.scrollGesturesEnabled = readBoolean(propValue, false);
        this.applyGestureOptions();
        return true;
      case PROP_ZOOM_GESTURES_ENABLED:
        this.zoomGesturesEnabled = readBoolean(propValue, false);
        this.applyGestureOptions();
        return true;
      case PROP_ROTATE_GESTURES_ENABLED:
        this.rotateGesturesEnabled = readBoolean(propValue, false);
        this.applyGestureOptions();
        return true;
      case PROP_TILT_GESTURES_ENABLED:
        this.tiltGesturesEnabled = readBoolean(propValue, false);
        this.applyGestureOptions();
        return true;
      case PROP_ALL_GESTURES_ENABLED:
        this.allGesturesEnabled = readBoolean(propValue, false);
        this.applyGestureOptions();
        return true;
      case EVENT_MAP_READY:
        this.mapReadyCallback = propValue as KuiklyRenderCallback;
        this.dispatchMapReady();
        return true;
      case EVENT_MAP_LOADED:
        this.mapLoadedCallback = propValue as KuiklyRenderCallback;
        this.dispatchMapLoaded();
        return true;
      case EVENT_MAP_CLICK:
        this.mapClickCallback = propValue as KuiklyRenderCallback;
        return true;
      case EVENT_MAP_LONG_CLICK:
        this.mapLongClickCallback = propValue as KuiklyRenderCallback;
        return true;
      case EVENT_MAP_POI_CLICK:
        this.mapPoiClickCallback = propValue as KuiklyRenderCallback;
        return true;
      case EVENT_CAMERA_CHANGE:
        this.cameraChangeCallback = propValue as KuiklyRenderCallback;
        return true;
      case EVENT_CAMERA_CHANGE_FINISHED:
        this.cameraChangeFinishedCallback = propValue as KuiklyRenderCallback;
        return true;
      case EVENT_LOCATION_CHANGED:
        this.locationChangedCallback = propValue as KuiklyRenderCallback;
        return true;
      case EVENT_LOCATION_ERROR:
        this.locationErrorCallback = propValue as KuiklyRenderCallback;
        return true;
      default:
        return super.setProp(propKey, propValue);
    }
  }

  call(method: string, params: KRAny, callback: KuiklyRenderCallback | null): KRAny {
    switch (method) {
      case 'moveCamera': {
        const record = parseRecord(params);
        const latitude = readNumber(record, 'latitude');
        const longitude = readNumber(record, 'longitude');
        const zoom = readNumber(record, 'zoom');
        if (latitude !== undefined && longitude !== undefined) {
          this.moveCamera(latitude, longitude, zoom, true);
        }
        if (callback) {
          callback(null);
        }
        return null;
      }
      default:
        return null;
    }
  }

  onComponentDisappear(): void {
    this.stopLocationUpdates();
  }

  private bindMapListeners(): void {
    if (!this.mapController || this.listenersBound) {
      return;
    }
    this.listenersBound = true;
    this.mapController.addOnCameraChangeListener(this.cameraChangeListener);
    this.mapController.addOnRegionChangeListener(this.regionChangeListener);
    this.mapController.addMapClickListener(this.mapClickListener);
    this.registerOptionalMapLongClickListener();
    this.registerOptionalMapPoiClickListener();
  }

  private registerOptionalMapLongClickListener(): void {
    const controller = this.mapController as OptionalMapLongClickController | undefined;
    if (!controller) {
      return;
    }
    if (controller.addMapLongClickListener) {
      controller.addMapLongClickListener(this.mapLongClickListener);
      return;
    }
    if (controller.addOnMapLongClickListener) {
      controller.addOnMapLongClickListener(this.mapLongClickListener);
    }
  }

  private registerOptionalMapPoiClickListener(): void {
    const controller = this.mapController as OptionalMapPoiClickController | undefined;
    if (!controller) {
      return;
    }
    if (controller.addMapPoiClickListener) {
      controller.addMapPoiClickListener(this.mapPoiClickListener);
      return;
    }
    if (controller.addPoiClickListener) {
      controller.addPoiClickListener(this.mapPoiClickListener);
      return;
    }
    if (controller.addAnnotationClickListener) {
      controller.addAnnotationClickListener(this.mapPoiClickListener);
    }
  }

  private applyAllProps(): void {
    this.applyDisplayOptions();
    this.applyGestureOptions();
    this.applyZoom(false);
    this.applyCameraCenterIfNeeded(false);
    this.applyLocationConfig();
  }

  private applyDisplayOptions(): void {
    if (!this.mapController) {
      return;
    }
    if (this.showsBuildings !== undefined) {
      this.mapController.setBuildingEnable(this.showsBuildings);
    }
    if (this.showsBuilding3d !== undefined) {
      this.mapController.setBuildingEffect3D(this.showsBuilding3d);
    }
    if (this.showsPoi !== undefined) {
      this.mapController.setAnnotationEnable(this.showsPoi);
    }
    if (this.showsTraffic !== undefined) {
      this.mapController.setTrafficEnable(this.showsTraffic);
    }
  }

  private applyGestureOptions(): void {
    if (!this.mapController) {
      return;
    }
    if (this.allGesturesEnabled !== undefined) {
      this.mapController.setAllGestureEnable(this.allGesturesEnabled);
    }
    if (this.scrollGesturesEnabled !== undefined) {
      this.mapController.setMoveGestureEnable(this.scrollGesturesEnabled);
    }
    if (this.zoomGesturesEnabled !== undefined) {
      this.mapController.setPinchGestureEnable(this.zoomGesturesEnabled);
      this.mapController.setDoubleTapByOneFingerGestureEnable(this.zoomGesturesEnabled);
      this.mapController.setSingleTapByTwoFingersGestureEnable(this.zoomGesturesEnabled);
    }
    if (this.rotateGesturesEnabled !== undefined) {
      this.mapController.setRotatedGestureEnable(this.rotateGesturesEnabled);
    }
    if (this.tiltGesturesEnabled !== undefined) {
      this.mapController.setSkewGestureEnable(this.tiltGesturesEnabled);
    }
  }

  private applyZoom(animated: boolean): void {
    if (!this.mapController) {
      return;
    }
    this.lastCameraReason = 'api';
    this.mapController.setScaleLevel(this.zoom, animated);
  }

  private applyCameraCenterIfNeeded(animated: boolean): void {
    if (!this.mapController || this.centerLatitude === undefined || this.centerLongitude === undefined) {
      return;
    }
    this.lastCameraReason = 'api';
    this.mapController.setCenter(this.centerLatitude, this.centerLongitude, animated);
  }

  private moveCamera(latitude: number, longitude: number, zoom?: number, animated: boolean = true): void {
    this.centerLatitude = latitude;
    this.centerLongitude = longitude;
    if (zoom !== undefined) {
      this.zoom = zoom;
    }
    this.applyCameraCenterIfNeeded(animated);
    if (zoom !== undefined) {
      this.applyZoom(animated);
    }
  }

  private applyLocationConfig(): void {
    if (!this.mapController) {
      return;
    }
    const showLocationMarker = this.showsUserLocation && this.myLocationButtonEnabled;
    this.mapController.setLocationMarkerEnable(showLocationMarker);
    if (!this.showsUserLocation) {
      this.stopLocationUpdates();
      return;
    }
    this.startLocationUpdatesIfNeeded();
  }

  private startLocationUpdatesIfNeeded(): void {
    if (!this.showsUserLocation || this.locationStarted) {
      return;
    }
    const manager = TencentLocationManager.createInstance();
    if (!manager) {
      this.dispatchLocationError(-1, 'TencentLocationManager.createInstance() returned undefined');
      return;
    }
    const request = TencentLocationRequest.default();
    request.setCoordinateType(TencentLocationConstant.CoordinateType.GCJ02);
    request.setRequestLevel(TencentLocationConstant.RequestLevel.ADMIN_AREA);
    request.setEnableSensorForDirection(true);
    request.setInterval(1);
    request.setInnerInterval(1);
    this.locationManager = manager;
    try {
      manager.startContinuousLocation(
        request,
        (location: TencentLocation) => {
          this.locationStarted = true;
          this.handleLocationChanged(location);
        },
        (error: TencentLocationError) => {
          this.dispatchLocationError(error.code, error.message || 'location failed');
        },
      );
      this.locationStarted = true;
    } catch (e) {
      this.dispatchLocationError(-1, `startContinuousLocation failed: ${String(e)}`);
    }
  }

  private stopLocationUpdates(): void {
    if (!this.locationManager) {
      this.locationStarted = false;
      return;
    }
    try {
      this.locationManager.stopContinuousLocation();
    } catch (_e) {
    }
    this.locationStarted = false;
    this.locationManager = undefined;
  }

  private handleLocationChanged(location: TencentLocation): void {
    const latitude = location.latitude;
    const longitude = location.longitude;
    if (latitude === undefined || longitude === undefined) {
      return;
    }
    const accuracy = location.accuracy ?? 0;
    const course = location.directionFromSensor ?? location.direction ?? 0;
    const locationInfo: LocationInfo = {
      position: new LatLng(latitude, longitude),
      accuracy: accuracy,
      course: course,
    };
    this.mapController?.setLocationMarkerEnable(true);
    this.mapController?.setLocation(locationInfo, true, 500);
    if (this.followUserLocation) {
      this.lastCameraReason = 'api';
      this.mapController?.setCenter(latitude, longitude, true);
    }
    const callback = this.locationChangedCallback;
    if (callback) {
      const payload: KRRecord = {
        'latitude': latitude,
        'longitude': longitude,
        'accuracy': accuracy,
        'provider': sourceToProvider(location.source),
      };
      callback(payload);
    }
  }

  private dispatchLocationError(code: number, message: string): void {
    const callback = this.locationErrorCallback;
    if (callback) {
      const payload: KRRecord = {
        'code': code,
        'message': message,
      };
      callback(payload);
    }
  }

  private dispatchMapReady(): void {
    if (!this.mapController) {
      return;
    }
    if (!this.mapReadyDispatched) {
      this.mapReadyDispatched = true;
    }
    const callback = this.mapReadyCallback;
    if (callback) {
      callback(null);
    }
  }

  private dispatchMapLoaded(): void {
    if (!this.mapController) {
      return;
    }
    if (!this.mapLoadedDispatched) {
      this.mapLoadedDispatched = true;
    }
    const callback = this.mapLoadedCallback;
    if (callback) {
      callback(null);
    }
  }

  private cameraPayload(): KRRecord {
    const payload: KRRecord = {
      'latitude': 0,
      'longitude': 0,
      'zoom': this.zoom,
      'tilt': 0,
      'bearing': 0,
      'reason': this.lastCameraReason,
    };
    if (!this.mapController) {
      return payload;
    }
    const center = this.mapController.getCenter() as KRAny;
    payload['latitude'] = this.readLat(center);
    payload['longitude'] = this.readLng(center);
    payload['zoom'] = this.mapController.getScaleLevel();
    payload['tilt'] = this.mapController.getSkew();
    payload['bearing'] = this.mapController.getRotate();
    return payload;
  }

  private pointPayload(point: KRAny): KRRecord {
    const payload: KRRecord = {
      'latitude': this.readLat(point),
      'longitude': this.readLng(point),
    };
    return payload;
  }

  private poiPayload(event: KRAny): KRRecord {
    const point = this.extractEventPoint(event);
    const record = this.asRecord(event);
    const poi = this.asRecord(record['poi']);
    const payload: KRRecord = {
      'latitude': this.readLat(point),
      'longitude': this.readLng(point),
      'name': readString(poi, 'name') || readString(record, 'name') || readString(record, 'title'),
      'poiId': readString(poi, 'poiId') || readString(poi, 'uid') || readString(record, 'poiId') || readString(record, 'uid'),
    };
    return payload;
  }

  private extractEventPoint(event: KRAny): KRAny {
    const record = this.asRecord(event);
    if (record['point'] !== undefined) {
      return record['point'];
    }
    if (record['position'] !== undefined) {
      return record['position'];
    }
    const poi = this.asRecord(record['poi']);
    if (poi['position'] !== undefined) {
      return poi['position'];
    }
    return event;
  }

  private readLat(value: KRAny): number {
    const record = this.asRecord(value);
    return readNumber(record, 'lat') ?? readNumber(record, 'latitude') ?? 0;
  }

  private readLng(value: KRAny): number {
    const record = this.asRecord(value);
    return readNumber(record, 'lng') ?? readNumber(record, 'longitude') ?? 0;
  }

  private asRecord(value: KRAny): Record<string, KRAny> {
    if (typeof value === 'object' && !Array.isArray(value) && value !== null) {
      return value as Record<string, KRAny>;
    }
    return {};
  }

  private toNumber(value: KRAny): number | undefined {
    if (typeof value === 'number') {
      return value;
    }
    if (typeof value === 'string' && value.length > 0) {
      const parsed = Number(value);
      return Number.isNaN(parsed) ? undefined : parsed;
    }
    return undefined;
  }
}

@Component
export struct KRMapContainer {
  @ObjectLink renderView: KRMapView;

  aboutToDisappear(): void {
    this.renderView.onComponentDisappear();
  }

  build() {
    Stack() {
      MapComponent({
        onReady: this.renderView.mapOnReady,
      })
        .width('100%')
        .height('100%')
    }
    .alignContent(Alignment.TopStart)
    .size({ width: '100%', height: '100%' })
  }
}

@Builder
function createKRMapView(view: KuiklyRenderBaseView) {
  KRMapContainer({ renderView: view as KRMapView });
}