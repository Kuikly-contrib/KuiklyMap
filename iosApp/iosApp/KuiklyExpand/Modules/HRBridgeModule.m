#import "HRBridgeModule.h"

#import <OpenKuiklyIOSRender/NSObject+KR.h>

static NSInteger const kHRToastViewTag = 202607021108;
static NSTimeInterval const kHRToastDisplayDuration = 1.5;

// 扩展桥接接口
/*
 * @brief Native暴露接口到kotlin侧，提供kotlin侧调用native能力
 */

@interface HRBridgeModule ()

- (UIWindow *)hr_activeWindow;

@end

@implementation HRBridgeModule

@synthesize hr_rootView;

- (void)copyToPasteboard:(NSDictionary *)args {
    NSDictionary *params = [args[KR_PARAM_KEY] hr_stringToDictionary];
    NSString *content = params[@"content"];
    UIPasteboard *pasteboard = [UIPasteboard generalPasteboard];
    pasteboard.string = content;
}

- (void)log:(NSDictionary *)args {
    NSDictionary *params = [args[KR_PARAM_KEY] hr_stringToDictionary];
    NSString *content = params[@"content"];
    NSLog(@"KuiklyRender:%@", content);
}

- (void)toast:(NSDictionary *)args {
    NSDictionary *params = [args[KR_PARAM_KEY] hr_stringToDictionary];
    NSString *content = [params[@"content"] isKindOfClass:NSString.class] ? params[@"content"] : @"";
    if (content.length == 0) {
        return;
    }
    dispatch_async(dispatch_get_main_queue(), ^{
        UIWindow *window = [self hr_activeWindow];
        if (!window) {
            return;
        }

        [[window viewWithTag:kHRToastViewTag] removeFromSuperview];

        CGFloat horizontalPadding = 16.0;
        CGFloat verticalPadding = 10.0;
        CGFloat maxWidth = MIN(CGRectGetWidth(window.bounds) - 32.0, 280.0);

        UILabel *messageLabel = [[UILabel alloc] init];
        messageLabel.numberOfLines = 0;
        messageLabel.textAlignment = NSTextAlignmentCenter;
        messageLabel.font = [UIFont systemFontOfSize:14.0 weight:UIFontWeightMedium];
        messageLabel.textColor = UIColor.whiteColor;
        messageLabel.text = content;

        CGSize textSize = [messageLabel sizeThatFits:CGSizeMake(MAX(maxWidth - horizontalPadding * 2.0, 0), CGFLOAT_MAX)];
        CGFloat toastWidth = MIN(maxWidth, textSize.width + horizontalPadding * 2.0);
        CGFloat toastHeight = textSize.height + verticalPadding * 2.0;

        UIView *toastView = [[UIView alloc] initWithFrame:CGRectMake(0, 0, toastWidth, toastHeight)];
        toastView.tag = kHRToastViewTag;
        toastView.alpha = 0.0;
        toastView.backgroundColor = [[UIColor blackColor] colorWithAlphaComponent:0.82];
        toastView.layer.cornerRadius = 10.0;
        toastView.layer.masksToBounds = YES;
        toastView.userInteractionEnabled = NO;

        messageLabel.frame = CGRectMake(horizontalPadding, verticalPadding, toastWidth - horizontalPadding * 2.0, textSize.height);
        [toastView addSubview:messageLabel];

        CGFloat safeAreaBottom = 0.0;
        if (@available(iOS 11.0, *)) {
            safeAreaBottom = window.safeAreaInsets.bottom;
        }
        CGFloat centerY = CGRectGetHeight(window.bounds) - safeAreaBottom - 88.0 - toastHeight * 0.5;
        toastView.center = CGPointMake(CGRectGetMidX(window.bounds), MAX(centerY, toastHeight));

        [window addSubview:toastView];

        [UIView animateWithDuration:0.2 animations:^{
            toastView.alpha = 1.0;
        } completion:^(BOOL finished) {
            [UIView animateWithDuration:0.2
                                  delay:kHRToastDisplayDuration
                                options:UIViewAnimationOptionCurveEaseInOut
                             animations:^{
                toastView.alpha = 0.0;
            } completion:^(BOOL finished2) {
                [toastView removeFromSuperview];
            }];
        }];
    });
}

- (UIWindow *)hr_activeWindow {
    if (self.hr_rootView.window) {
        return self.hr_rootView.window;
    }

    if (@available(iOS 13.0, *)) {
        for (UIScene *scene in UIApplication.sharedApplication.connectedScenes) {
            if (scene.activationState != UISceneActivationStateForegroundActive || ![scene isKindOfClass:UIWindowScene.class]) {
                continue;
            }
            for (UIWindow *window in ((UIWindowScene *)scene).windows) {
                if (window.isKeyWindow) {
                    return window;
                }
            }
        }
    }

    return UIApplication.sharedApplication.keyWindow;
}

@end
