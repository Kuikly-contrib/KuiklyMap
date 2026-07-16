import SwiftUI

@main
struct iOSApp: App {
	init() {
		// 腾讯地图初始化（必须在任何 MapView 创建前完成）：
		// 1. 同意隐私协议
		// 2. 设置从腾讯地图官网申请的 Key
		QMapServices.sharedServices().setPrivacyAgreement(true)
		QMapServices.sharedServices().apiKey = "YOUR_TENCENT_MAP_KEY"
	}

	var body: some Scene {
		WindowGroup {
			ContentView()
		}
	}
}
