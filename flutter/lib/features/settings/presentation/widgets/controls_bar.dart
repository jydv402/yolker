import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'package:yolker/app_providers.dart';
import 'package:yolker/core/keyboard_height.dart';
import 'package:yolker/features/settings/presentation/settings_notifier.dart';
import 'package:yolker/theme/haptic_theme.dart';

class ControlsBar extends ConsumerWidget {
  const new({
    required this.hasFolderAccess,
    required this.onPickFolder,
    super.key,
  });

  final bool hasFolderAccess;
  final VoidCallback onPickFolder;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final haptics = HapticTheme.of(context);
    final heightDp = ref.watch(
      settingsProvider.select(
        (s) => s.value?.keyboardHeightDp ?? defaultKeyboardHeightDp,
      ),
    );
    final isImeEnabled = ref.watch(
      settingsProvider.select((s) => s.value?.isImeEnabled ?? false),
    );
    final isHapticsEnabled = ref.watch(isHapticsEnabledProvider);
    final colorScheme = Theme.of(context).colorScheme;

    return ColoredBox(
      color: colorScheme.surfaceContainerLow,
      child: Padding(
        padding: const .symmetric(horizontal: 12, vertical: 8),
        child: Column(
          mainAxisSize: .min,
          crossAxisAlignment: .stretch,
          children: [
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                FilledButton.tonalIcon(
                  onPressed: () {
                    fireHaptic(ref, haptics.commit);
                    onPickFolder();
                  },
                  icon: const Icon(Icons.folder_open),
                  label: Text(
                    hasFolderAccess ? 'Change folder' : 'Pick Media folder',
                  ),
                ),
                if (!isImeEnabled)
                  FilledButton.icon(
                    onPressed: () {
                      fireHaptic(ref, haptics.commit);
                      ref
                          .read(settingsProvider.notifier)
                          .openImeSettings()
                          .ignore();
                    },
                    icon: const Icon(Icons.keyboard),
                    label: const Text('Enable keyboard'),
                  )
                else
                  OutlinedButton.icon(
                    onPressed: () {
                      fireHaptic(ref, haptics.select);
                      ref
                          .read(settingsProvider.notifier)
                          .showImePicker()
                          .ignore();
                    },
                    icon: const Icon(Icons.keyboard),
                    label: const Text('Switch keyboard'),
                  ),
              ],
            ),
            const SizedBox(height: 6),
            Row(
              children: [
                Text(
                  'Height: $heightDp dp',
                  style: Theme.of(context).textTheme.labelMedium,
                ),
                Expanded(
                  child: Slider(
                    value: heightDp.toDouble(),
                    min: minKeyboardHeightDp.toDouble(),
                    max: maxKeyboardHeightDp.toDouble(),
                    divisions:
                        (maxKeyboardHeightDp - minKeyboardHeightDp) ~/
                        keyboardHeightStepDp,
                    onChanged: (value) async {
                      final changed = await ref
                          .read(settingsProvider.notifier)
                          .setKeyboardHeight(value.round());
                      if (changed) fireHaptic(ref, haptics.select);
                    },
                  ),
                ),
                const Text('Haptics'),
                Switch(
                  value: isHapticsEnabled,
                  onChanged: (enabled) async {
                    await ref
                        .read(isHapticsEnabledProvider.notifier)
                        .setEnabled(enabled);
                    if (enabled) fireHaptic(ref, haptics.select);
                  },
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
