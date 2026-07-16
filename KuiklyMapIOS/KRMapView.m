#import "KRMapView.h"

#import <MapKit/MapKit.h>
#import <QMapKit/QMapKit.h>
#import <OpenKuiklyIOSRender/KuiklyRenderView.h>
#import <OpenKuiklyIOSRender/UIView+CSS.h>

static CGFloat const KRMapDefaultZoom = 16.0;
static NSString * const KRMapApiKey = @"yourKey";

static void KRMapEnsureServicesConfigured(void) {
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        // 隐私合规：必须在任何地图功能前同意隐私协议，否则 SDK 会禁用地图并提示
        // "请先调用 setPrivacyAgreement 接口且同意"
        // 注意：setPrivacyAgreement: 是 QMapServices 的实例方法，需通过 sharedServices 调用
        [[QMapServices sharedServices] setPrivacyAgreement:YES];
        [QMapServices sharedServices].APIKey = KRMapApiKey;
    });
}

static NSDictionary *KRMapDictionaryFromParams(id _Nullable params) {
    if ([params isKindOfClass:[NSDictionary class]]) {
        return (NSDictionary *)params;
    }
    if ([params isKindOfClass:[NSString class]]) {
        NSData *data = [(NSString *)params dataUsingEncoding:NSUTF8StringEncoding];
        if (data.length == 0) {
            return @{};
        }
        NSDictionary *json = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];
        if ([json isKindOfClass:[NSDictionary class]]) {
            return json;
        }
    }
    return @{};
}

static NSNumber * _Nullable KRMapNumberValue(NSDictionary *dict, NSString *key) {
    id value = dict[key];
    if ([value isKindOfClass:[NSNumber class]]) {
        return value;
    }
    if ([value isKindOfClass:[NSString class]]) {
        NSString *string = (NSString *)value;
        if (string.length == 0) {
            return nil;
        }
        return @([string doubleValue]);
    }
    return nil;
}

static BOOL KRMapCoordinateIsValid(CLLocationCoordinate2D coordinate) {
    return CLLocationCoordinate2DIsValid(coordinate)
        && !isnan(coordinate.latitude)
        && !isnan(coordinate.longitude);
}

static id _Nullable KRMapSafeValueForKey(id object, NSString *key) {
    if (object == nil || key.length == 0) {
        return nil;
    }
    SEL selector = NSSelectorFromString(key);
    if ([object respondsToSelector:selector]) {
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Warc-performSelector-leaks"
        return [object performSelector:selector];
#pragma clang diagnostic pop
    }
    @try {
        return [object valueForKey:key];
    } @catch (__unused NSException *exception) {
        return nil;
    }
}

@interface KRMapView () <QMapViewDelegate, UIGestureRecognizerDelegate>

@property (nonatomic, strong) QMapView *mapView;

@property (nonatomic, assign) BOOL mapReadyDispatched;
@property (nonatomic, assign) BOOL mapLoadedDispatched;
@property (nonatomic, assign) CGFloat zoom;
@property (nonatomic, strong, nullable) NSNumber *centerLatitude;
@property (nonatomic, strong, nullable) NSNumber *centerLongitude;
@property (nonatomic, assign) BOOL showsUserLocation;
@property (nonatomic, assign) BOOL followUserLocation;
@property (nonatomic, assign) BOOL myLocationButtonEnabled;
@property (nonatomic, strong, nullable) NSNumber *showsBuildings;
@property (nonatomic, strong, nullable) NSNumber *showsBuilding3d;
@property (nonatomic, strong, nullable) NSNumber *showsPoi;
@property (nonatomic, strong, nullable) NSNumber *showsTraffic;
@property (nonatomic, strong, nullable) NSNumber *scrollGesturesEnabled;
@property (nonatomic, strong, nullable) NSNumber *zoomGesturesEnabled;
@property (nonatomic, strong, nullable) NSNumber *rotateGesturesEnabled;
@property (nonatomic, strong, nullable) NSNumber *tiltGesturesEnabled;
@property (nonatomic, strong, nullable) NSNumber *allGesturesEnabled;

@property (nonatomic, copy, nullable) KuiklyRenderCallback mapReadyCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback mapLoadedCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback mapClickCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback mapLongClickCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback mapPoiClickCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback cameraChangeCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback cameraChangeFinishedCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback locationChangedCallback;
@property (nonatomic, copy, nullable) KuiklyRenderCallback locationErrorCallback;

@end

@implementation KRMapView

@synthesize hr_rootView;

- (instancetype)init {
    self = [super initWithFrame:CGRectZero];
    if (self) {
        KRMapEnsureServicesConfigured();

        _zoom = KRMapDefaultZoom;
        _myLocationButtonEnabled = YES;

        self.clipsToBounds = YES;

        _mapView = [[QMapView alloc] initWithFrame:self.bounds];
        _mapView.delegate = self;
        _mapView.autoresizingMask = UIViewAutoresizingFlexibleWidth | UIViewAutoresizingFlexibleHeight;
        [self addSubview:_mapView];

        UILongPressGestureRecognizer *longPress = [[UILongPressGestureRecognizer alloc] initWithTarget:self action:@selector(handleLongPress:)];
        longPress.delegate = self;
        [_mapView addGestureRecognizer:longPress];

        [self applyLocationConfig];
        [self applyDisplayOptions];
        [self applyGestureOptions];
    }
    return self;
}

#pragma mark - KuiklyRenderViewExportProtocol

- (void)hrv_setPropWithKey:(NSString * _Nonnull)propKey propValue:(id _Nonnull)propValue {
    if ([propKey isEqualToString:@"centerLatitude"]) {
        self.centerLatitude = KRMapNumberValue(@{ propKey: propValue }, propKey);
        [self applyCameraCenterIfNeededAnimated:NO];
        return;
    }
    if ([propKey isEqualToString:@"centerLongitude"]) {
        self.centerLongitude = KRMapNumberValue(@{ propKey: propValue }, propKey);
        [self applyCameraCenterIfNeededAnimated:NO];
        return;
    }
    if ([propKey isEqualToString:@"zoom"]) {
        NSNumber *zoomValue = KRMapNumberValue(@{ propKey: propValue }, propKey);
        self.zoom = zoomValue != nil ? zoomValue.doubleValue : KRMapDefaultZoom;
        [self applyCameraCenterIfNeededAnimated:NO];
        return;
    }
    if ([propKey isEqualToString:@"showsUserLocation"]) {
        self.showsUserLocation = [propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO;
        [self applyLocationConfig];
        return;
    }
    if ([propKey isEqualToString:@"followUserLocation"]) {
        self.followUserLocation = [propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO;
        [self applyLocationConfig];
        return;
    }
    if ([propKey isEqualToString:@"myLocationButtonEnabled"]) {
        self.myLocationButtonEnabled = [propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : YES;
        return;
    }
    if ([propKey isEqualToString:@"showsBuildings"]) {
        self.showsBuildings = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyDisplayOptions];
        return;
    }
    if ([propKey isEqualToString:@"showsBuilding3d"]) {
        self.showsBuilding3d = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyDisplayOptions];
        return;
    }
    if ([propKey isEqualToString:@"showsPoi"]) {
        self.showsPoi = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyDisplayOptions];
        return;
    }
    if ([propKey isEqualToString:@"showsTraffic"]) {
        self.showsTraffic = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyDisplayOptions];
        return;
    }
    if ([propKey isEqualToString:@"scrollGesturesEnabled"]) {
        self.scrollGesturesEnabled = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyGestureOptions];
        return;
    }
    if ([propKey isEqualToString:@"zoomGesturesEnabled"]) {
        self.zoomGesturesEnabled = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyGestureOptions];
        return;
    }
    if ([propKey isEqualToString:@"rotateGesturesEnabled"]) {
        self.rotateGesturesEnabled = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyGestureOptions];
        return;
    }
    if ([propKey isEqualToString:@"tiltGesturesEnabled"]) {
        self.tiltGesturesEnabled = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyGestureOptions];
        return;
    }
    if ([propKey isEqualToString:@"allGesturesEnabled"]) {
        self.allGesturesEnabled = @([propValue respondsToSelector:@selector(boolValue)] ? [propValue boolValue] : NO);
        [self applyGestureOptions];
        return;
    }
    if ([propKey isEqualToString:@"mapReady"]) {
        self.mapReadyCallback = propValue;
        if (self.mapReadyDispatched && self.mapReadyCallback) {
            self.mapReadyCallback(nil);
        } else {
            [self dispatchMapReadyIfNeeded];
        }
        return;
    }
    if ([propKey isEqualToString:@"mapLoaded"]) {
        self.mapLoadedCallback = propValue;
        if (self.mapLoadedDispatched && self.mapLoadedCallback) {
            self.mapLoadedCallback(nil);
        }
        return;
    }
    if ([propKey isEqualToString:@"mapClick"]) {
        self.mapClickCallback = propValue;
        return;
    }
    if ([propKey isEqualToString:@"mapLongClick"]) {
        self.mapLongClickCallback = propValue;
        return;
    }
    if ([propKey isEqualToString:@"mapPoiClick"]) {
        self.mapPoiClickCallback = propValue;
        return;
    }
    if ([propKey isEqualToString:@"cameraChange"]) {
        self.cameraChangeCallback = propValue;
        return;
    }
    if ([propKey isEqualToString:@"cameraChangeFinished"]) {
        self.cameraChangeFinishedCallback = propValue;
        return;
    }
    if ([propKey isEqualToString:@"locationChanged"]) {
        self.locationChangedCallback = propValue;
        return;
    }
    if ([propKey isEqualToString:@"locationError"]) {
        self.locationErrorCallback = propValue;
        return;
    }

    KUIKLY_SET_CSS_COMMON_PROP;
}

- (void)hrv_callWithMethod:(NSString * _Nonnull)method
                    params:(NSString * _Nullable)params
                  callback:(KuiklyRenderCallback _Nullable)callback {
    NSDictionary *arguments = KRMapDictionaryFromParams(params);

    if ([method isEqualToString:@"moveCamera"]) {
        NSNumber *latitude = KRMapNumberValue(arguments, @"latitude");
        NSNumber *longitude = KRMapNumberValue(arguments, @"longitude");
        NSNumber *zoomValue = KRMapNumberValue(arguments, @"zoom");
        CLLocationCoordinate2D coordinate = CLLocationCoordinate2DMake(latitude.doubleValue, longitude.doubleValue);
        if (latitude != nil && longitude != nil && KRMapCoordinateIsValid(coordinate)) {
            self.centerLatitude = latitude;
            self.centerLongitude = longitude;
            if (zoomValue != nil) {
                self.zoom = zoomValue.doubleValue;
            }
            [self moveCameraToCoordinate:coordinate zoom:self.zoom animated:YES];
        }
        if (callback) {
            callback(nil);
        }
        return;
    }

    KUIKLY_CALL_CSS_METHOD;
}

#pragma mark - Override

- (void)layoutSubviews {
    [super layoutSubviews];
    self.mapView.frame = self.bounds;
    [self dispatchMapReadyIfNeeded];
    [self dispatchMapLoadedIfNeeded];
}

- (void)didMoveToWindow {
    [super didMoveToWindow];
    [self dispatchMapReadyIfNeeded];
    [self dispatchMapLoadedIfNeeded];
}

#pragma mark - Helpers

- (void)dispatchMapReadyIfNeeded {
    if (self.window == nil || CGRectIsEmpty(self.bounds) || self.mapReadyDispatched) {
        return;
    }
    self.mapReadyDispatched = YES;
    if (self.mapReadyCallback) {
        self.mapReadyCallback(nil);
    }
}

- (void)dispatchMapLoadedIfNeeded {
    if (self.window == nil || CGRectIsEmpty(self.bounds) || self.mapLoadedDispatched) {
        return;
    }
    self.mapLoadedDispatched = YES;
    if (self.mapLoadedCallback) {
        self.mapLoadedCallback(nil);
    }
}

- (void)applyCameraCenterIfNeededAnimated:(BOOL)animated {
    if (self.centerLatitude == nil || self.centerLongitude == nil) {
        return;
    }
    CLLocationCoordinate2D coordinate = CLLocationCoordinate2DMake(self.centerLatitude.doubleValue, self.centerLongitude.doubleValue);
    if (!KRMapCoordinateIsValid(coordinate)) {
        return;
    }
    [self moveCameraToCoordinate:coordinate zoom:self.zoom animated:animated];
}

- (void)moveCameraToCoordinate:(CLLocationCoordinate2D)coordinate zoom:(CGFloat)zoom animated:(BOOL)animated {
    if (!KRMapCoordinateIsValid(coordinate)) {
        return;
    }
    if (animated) {
        [self.mapView setCenterCoordinate:coordinate animated:YES];
        [self.mapView setZoomLevel:zoom animated:YES];
    } else {
        self.mapView.centerCoordinate = coordinate;
        self.mapView.zoomLevel = zoom;
    }
}

- (void)applyLocationConfig {
    self.mapView.showsUserLocation = self.showsUserLocation;
    if (!self.showsUserLocation) {
        self.mapView.userTrackingMode = QUserTrackingModeNone;
        return;
    }
    self.mapView.userTrackingMode = self.followUserLocation ? QUserTrackingModeFollow : QUserTrackingModeNone;
}

- (void)applyDisplayOptions {
    if (self.showsBuildings != nil) {
        self.mapView.showsBuildings = self.showsBuildings.boolValue;
    }
    if (self.showsBuilding3d != nil) {
        self.mapView.shows3DBuildings = self.showsBuilding3d.boolValue;
    }
    if (self.showsTraffic != nil) {
        self.mapView.showsTraffic = self.showsTraffic.boolValue;
    }
    if (self.showsPoi != nil) {
        @try {
            [self.mapView setValue:self.showsPoi forKey:@"showsPoi"];
        } @catch (__unused NSException *exception) {
        }
    }
}

- (void)applyGestureOptions {
    if (self.allGesturesEnabled != nil) {
        BOOL enabled = self.allGesturesEnabled.boolValue;
        self.mapView.scrollEnabled = enabled;
        self.mapView.zoomEnabled = enabled;
        self.mapView.rotateEnabled = enabled;
        self.mapView.overlookingEnabled = enabled;
    }
    if (self.scrollGesturesEnabled != nil) {
        self.mapView.scrollEnabled = self.scrollGesturesEnabled.boolValue;
    }
    if (self.zoomGesturesEnabled != nil) {
        self.mapView.zoomEnabled = self.zoomGesturesEnabled.boolValue;
    }
    if (self.rotateGesturesEnabled != nil) {
        self.mapView.rotateEnabled = self.rotateGesturesEnabled.boolValue;
    }
    if (self.tiltGesturesEnabled != nil) {
        self.mapView.overlookingEnabled = self.tiltGesturesEnabled.boolValue;
    }
}

- (NSDictionary *)latLngPayload:(CLLocationCoordinate2D)coordinate {
    return @{
        @"latitude": @(coordinate.latitude),
        @"longitude": @(coordinate.longitude),
    };
}

- (NSDictionary *)cameraPayloadWithReason:(NSString *)reason {
    CLLocationCoordinate2D center = self.mapView.centerCoordinate;
    return @{
        @"latitude": @(center.latitude),
        @"longitude": @(center.longitude),
        @"zoom": @(self.mapView.zoomLevel),
        @"tilt": @(self.mapView.overlooking),
        @"bearing": @(self.mapView.rotation),
        @"reason": reason ?: @"",
    };
}

- (void)handleLongPress:(UILongPressGestureRecognizer *)gestureRecognizer {
    if (gestureRecognizer.state != UIGestureRecognizerStateBegan) {
        return;
    }
    CGPoint point = [gestureRecognizer locationOfTouch:0 inView:self.mapView];
    CLLocationCoordinate2D coordinate = [self.mapView convertPoint:point toCoordinateFromView:self.mapView];
    if (!KRMapCoordinateIsValid(coordinate)) {
        return;
    }
    if (self.mapLongClickCallback) {
        self.mapLongClickCallback([self latLngPayload:coordinate]);
    }
}

- (BOOL)gestureRecognizer:(UIGestureRecognizer *)gestureRecognizer shouldRecognizeSimultaneouslyWithGestureRecognizer:(UIGestureRecognizer *)otherGestureRecognizer {
    return YES;
}

#pragma mark - QMapViewDelegate

- (void)mapView:(QMapView *)mapView didTapAtCoordinate:(CLLocationCoordinate2D)coordinate {
    if (self.mapClickCallback) {
        self.mapClickCallback([self latLngPayload:coordinate]);
    }
}

- (void)mapView:(QMapView *)mapView didTapPoi:(QPoiInfo *)poi {
    CLLocationCoordinate2D coordinate = kCLLocationCoordinate2DInvalid;
    id coordinateValue = KRMapSafeValueForKey(poi, @"coordinate");
    if (coordinateValue != nil) {
        @try {
            coordinate = [coordinateValue MKCoordinateValue];
        } @catch (__unused NSException *exception) {
            coordinate = kCLLocationCoordinate2DInvalid;
        }
    }
    if (!KRMapCoordinateIsValid(coordinate)) {
        NSNumber *latitude = KRMapSafeValueForKey(poi, @"latitude");
        NSNumber *longitude = KRMapSafeValueForKey(poi, @"longitude");
        if ([latitude respondsToSelector:@selector(doubleValue)] && [longitude respondsToSelector:@selector(doubleValue)]) {
            coordinate = CLLocationCoordinate2DMake(latitude.doubleValue, longitude.doubleValue);
        }
    }
    NSString *name = @"";
    id nameValue = KRMapSafeValueForKey(poi, @"name") ?: KRMapSafeValueForKey(poi, @"title");
    if ([nameValue isKindOfClass:[NSString class]]) {
        name = nameValue;
    }
    NSString *poiId = @"";
    id poiIdValue = KRMapSafeValueForKey(poi, @"poiId") ?: KRMapSafeValueForKey(poi, @"uid") ?: KRMapSafeValueForKey(poi, @"identifier");
    if ([poiIdValue isKindOfClass:[NSString class]]) {
        poiId = poiIdValue;
    } else if ([poiIdValue respondsToSelector:@selector(stringValue)]) {
        poiId = [poiIdValue stringValue];
    }
    if (self.mapPoiClickCallback) {
        self.mapPoiClickCallback(@{
            @"latitude": @(KRMapCoordinateIsValid(coordinate) ? coordinate.latitude : 0),
            @"longitude": @(KRMapCoordinateIsValid(coordinate) ? coordinate.longitude : 0),
            @"name": name ?: @"",
            @"poiId": poiId ?: @"",
        });
    }
}

- (void)mapView:(QMapView *)mapView regionWillChangeAnimated:(BOOL)animated gesture:(BOOL)bGesture {
    if (self.cameraChangeCallback) {
        self.cameraChangeCallback([self cameraPayloadWithReason:bGesture ? @"gesture" : @"api"]);
    }
}

- (void)mapView:(QMapView *)mapView regionDidChangeAnimated:(BOOL)animated gesture:(BOOL)bGesture {
    [self dispatchMapLoadedIfNeeded];
    if (self.cameraChangeFinishedCallback) {
        self.cameraChangeFinishedCallback([self cameraPayloadWithReason:bGesture ? @"gesture" : @"api"]);
    }
}

- (void)mapView:(QMapView *)mapView didUpdateUserLocation:(QUserLocation *)userLocation fromHeading:(BOOL)fromHeading {
    CLLocation *location = userLocation.location;
    if (location == nil) {
        return;
    }
    if (self.locationChangedCallback) {
        self.locationChangedCallback(@{
            @"latitude": @(location.coordinate.latitude),
            @"longitude": @(location.coordinate.longitude),
            @"accuracy": @(location.horizontalAccuracy),
            @"provider": @"native",
        });
    }
}

- (void)mapView:(QMapView *)mapView didFailToLocateUserWithError:(NSError *)error {
    if (self.locationErrorCallback) {
        self.locationErrorCallback(@{
            @"code": @(error.code),
            @"message": error.localizedDescription ?: @"location failed",
        });
    }
}

@end
