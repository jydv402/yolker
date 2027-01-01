import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:update_checker_bottom_sheet/update_checker_bottom_sheet.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/theme/motion_tokens.dart';

/// GitHub repository used by `update_checker_bottom_sheet` for release checks.
const String yolkerGithubRepo = 'jydv402/yolker';

/// Builds a sectioned [UpdateCheckerThemeData] matching Yolker's active dark or
/// light theme and `_BigSettingsCard` styling.
UpdateCheckerThemeData buildYolkerUpdateCheckerTheme(BuildContext context) {
  final colorScheme = Theme.of(context).colorScheme;
  final textTheme = Theme.of(context).textTheme;

  return UpdateCheckerThemeData(
    colors: UpdateCheckerColors(
      backgroundColor: colorScheme.surfaceContainer,
      textColor: colorScheme.onSurface,
      secondaryTextColor: colorScheme.onSurfaceVariant,
      accentColor: colorScheme.primary,
      accentTextColor: colorScheme.onPrimary,
      pillColor: colorScheme.surfaceContainerHigh,
      boxColor: colorScheme.outlineVariant,
      handleColor: colorScheme.outline,
      borderColor: colorScheme.outlineVariant,
      errorColor: colorScheme.error,
    ),
    sheetTheme: UpdateCheckerSheetTheme(
      borderRadius: 28,
      padding: const EdgeInsetsDirectional.fromSTEB(24, 16, 24, 28),
      showBorder: true,
      borderWidth: 1,
      borderColor: colorScheme.outlineVariant,
      sectionSpacing: 20,
      useSafeArea: false,
      showHandle: true,
      handleWidth: 36,
      handleHeight: 4,
      handleBorderRadius: 2,
      handleColor: colorScheme.outline,
      showCloseButton: false,
    ),
    headerTheme: UpdateCheckerHeaderTheme(
      updateIcon: Icons.system_update_rounded,
      upToDateIcon: Icons.check_circle_rounded,
      noInternetIcon: Icons.wifi_off_rounded,
      showIconBadge: true,
      iconBadgeSize: 48,
      iconBadgeShape: BoxShape.rectangle,
      iconBadgeBorderRadius: 16,
      iconBadgeColor: colorScheme.primaryContainer,
      iconColor: colorScheme.onPrimaryContainer,
      iconSize: 24,
      titleVersionSpacing: 4,
      titleStyle: textTheme.headlineSmall?.copyWith(
        fontWeight: .w600,
        letterSpacing: -0.3,
        color: colorScheme.onSurface,
      ),
      versionStyle: textTheme.bodyMedium?.copyWith(
        color: colorScheme.onSurfaceVariant,
        fontFeatures: const [.tabularFigures()],
      ),
    ),
    changelogTheme: UpdateCheckerChangelogTheme(
      backgroundColor: colorScheme.surfaceContainerHigh,
      borderRadius: 20,
      padding: const EdgeInsetsDirectional.all(16),
      showBorder: true,
      borderWidth: 1,
      borderColor: colorScheme.outlineVariant,
      collapsedMaxHeight: 160,
      expandedMaxHeight: 400,
      showExpandButton: true,
      showExpandLabel: true,
      expandIcon: Icons.expand_more_rounded,
      collapseIcon: Icons.expand_less_rounded,
      expandIconColor: colorScheme.primary,
      expandButtonTextStyle: textTheme.labelMedium?.copyWith(
        fontWeight: .w600,
        color: colorScheme.primary,
      ),
      showScrollbar: true,
      scrollbarThumbVisibility: false,
      expandAnimationDuration: MotionTokens.resolve(
        context,
        MotionTokens.medium,
      ),
      expandAnimationCurve: MotionTokens.standard,
      selectable: true,
      labelStyle: textTheme.titleMedium?.copyWith(
        fontWeight: .w600,
        color: colorScheme.onSurface,
      ),
      contentStyle: textTheme.bodyMedium?.copyWith(
        color: colorScheme.onSurfaceVariant,
        height: 1.45,
      ),
    ),
    buttonTheme: UpdateCheckerButtonTheme(
      borderRadius: 50,
      minHeight: 54,
      buttonSpacing: 12,
      elevation: 0,
      primaryBackgroundColor: colorScheme.primary,
      primaryForegroundColor: colorScheme.onPrimary,
      primaryTextStyle: textTheme.labelLarge?.copyWith(
        fontWeight: .w600,
        color: colorScheme.onPrimary,
      ),
      primaryIcon: Icons.download_rounded,
      secondaryForegroundColor: colorScheme.onSurface,
      secondaryBorderColor: colorScheme.outline,
      secondaryTextStyle: textTheme.labelLarge?.copyWith(fontWeight: .w600),
      redirectForegroundColor: colorScheme.onSurfaceVariant,
      redirectBorderColor: colorScheme.outlineVariant,
      redirectIcon: Icons.open_in_new_rounded,
      redirectTextStyle: textTheme.labelLarge?.copyWith(fontWeight: .w500),
    ),
    progressTheme: UpdateCheckerProgressTheme(
      minHeight: 8,
      borderRadius: 8,
      trackColor: colorScheme.outlineVariant,
      fillColor: colorScheme.primary,
      showPercentage: true,
      percentageStyle: textTheme.labelLarge?.copyWith(
        color: colorScheme.primary,
        fontWeight: .w600,
        fontFeatures: const [.tabularFigures()],
      ),
      statusStyle: textTheme.bodySmall?.copyWith(
        color: colorScheme.onSurfaceVariant,
      ),
      cancelTextColor: colorScheme.error,
      cancelBorderRadius: 50,
    ),
    strings: const UpdateCheckerStrings(
      updateAvailableTitle: 'Yolker update available',
      upToDateTitle: 'Up to date',
      upToDateMessage: "You're already running the latest version of Yolker.",
      whatsNewLabel: 'Release notes',
      expandChangelogLabel: 'Show more',
      collapseChangelogLabel: 'Show less',
      updateNowButton: 'Update now',
      notNowButton: 'Later',
      redirectButton: 'Open on GitHub',
      okayButton: 'Done',
      cancelButton: 'Cancel',
    ),
  );
}

/// Checks GitHub Releases for a newer Yolker build and presents the styled
/// bottom sheet when an update is available (or always if [showIfUpToDate]).
Future<bool> checkForYolkerUpdates(
  BuildContext context,
  WidgetRef ref, {
  required bool showIfUpToDate,
}) {
  return UpdateChecker.check(
    context,
    githubRepo: yolkerGithubRepo,
    androidProviderAuthority: 'com.jdmakes.yolker.fileprovider',
    showIfUpToDate: showIfUpToDate,
    showRedirectButton: true,
    enableHaptics: ref.read(isHapticsEnabledProvider),
    enableDebugLogs: kDebugMode,
    theme: buildYolkerUpdateCheckerTheme(context),
  );
}
