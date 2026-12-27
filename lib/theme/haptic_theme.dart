import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'package:yolker/app_providers.dart';

typedef HapticSlot = Future<void> Function()?;

@immutable
final class HapticTheme extends ThemeExtension<HapticTheme> {
  const new({
    this.select,
    this.commit,
    this.reject,
    this.success,
    this.transition,
    this.scan,
  });

  static const yolkerDefault = HapticTheme(
    select: HapticFeedback.selectionClick,
    commit: HapticFeedback.lightImpact,
    // Rejection is acknowledged, never amplified with heavyImpact.
    reject: HapticFeedback.lightImpact,
    success: HapticFeedback.mediumImpact,
    // transition and scan are declared silences (null).
  );

  final HapticSlot select;
  final HapticSlot commit;
  final HapticSlot reject;
  final HapticSlot success;
  final HapticSlot transition;
  final HapticSlot scan;

  static HapticTheme of(BuildContext context) {
    final ext = Theme.of(context).extension<HapticTheme>();
    assert(ext != null, 'HapticTheme must be registered on ThemeData.');
    return ext ?? yolkerDefault;
  }

  @override
  HapticTheme copyWith({
    HapticSlot select,
    HapticSlot commit,
    HapticSlot reject,
    HapticSlot success,
    HapticSlot transition,
    HapticSlot scan,
  }) => HapticTheme(
    select: select ?? this.select,
    commit: commit ?? this.commit,
    reject: reject ?? this.reject,
    success: success ?? this.success,
    transition: transition ?? this.transition,
    scan: scan ?? this.scan,
  );

  @override
  HapticTheme lerp(covariant ThemeExtension<HapticTheme>? other, double t) {
    if (other is! HapticTheme) return this;
    return t < 0.5 ? this : other;
  }
}

void fireHaptic(WidgetRef ref, HapticSlot slot) {
  if (!ref.read(isHapticsEnabledProvider)) return;
  final future = slot?.call();
  if (future != null) {
    future.ignore();
  }
}
