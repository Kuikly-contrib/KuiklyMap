Pod::Spec.new do |spec|
  spec.name             = 'KuiklyMapIOS'
  spec.version          = ENV['kuiklyBizVersion'] || '0.0.2'
  spec.summary          = 'KuiklyMap iOS SDK'
  spec.description      = <<-DESC
  KuiklyMap is an iOS SDK that provides Tencent Map capabilities for Kuikly cross-platform applications.
  DESC
  spec.homepage         = 'https://kuikly.tencent.com'
  spec.license          = { :type => 'MIT' }
  spec.author           = { 'Kuikly' => 'kuikly@tencent.com' }
  spec.source           = { :http => '' }
  spec.ios.deployment_target = '14.1'

  spec.requires_arc     = true
  spec.frameworks       = 'Foundation', 'UIKit', 'CoreLocation', 'MapKit'

  spec.source_files     = 'KuiklyMapIOS/*.{h,m}'
  spec.public_header_files = 'KuiklyMapIOS/*.h'

  spec.static_framework = true

  spec.dependency 'OpenKuiklyIOSRender'
  spec.dependency 'Tencent-MapSDK', '~> 5.1.0'
  spec.dependency 'Tencent-MapVisualPlugin', '3.1.0'
  spec.dependency 'Tencent-MapFoundation', '>=3.3.0'
  spec.dependency 'Tencent-MapUtils', '1.2.3'

end
