import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/keyboard_height.dart';
import 'package:yolker/features/settings/presentation/settings_notifier.dart';
import 'package:yolker/features/stickers/presentation/stickers_notifier.dart';
import 'package:yolker/theme/haptic_theme.dart';

class SettingsScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends ConsumerState<SettingsScreen> {
  late final AppLifecycleListener _lifecycle;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(
      onResume: () {
        if (!mounted) return;
        ref.read(settingsProvider.notifier).refreshImeStatus().ignore();
      },
    );
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  Future<void> _pickFolder() async {
    final haptics = HapticTheme.of(context);
    fireHaptic(ref, haptics.commit);
    final ok = await ref.read(stickersProvider.notifier).pickFolder();
    if (!mounted) return;
    if (ok) {
      fireHaptic(ref, haptics.success);
    } else if (ref.read(stickersProvider).value?.errorMessage != null) {
      fireHaptic(ref, haptics.reject);
    }
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final haptics = HapticTheme.of(context);
    final hasAccess = ref.watch(
      stickersProvider.select((s) => s.value?.hasFolderAccess ?? false),
    );
    final heightDp = ref.watch(
      settingsProvider.select(
        (s) => s.value?.keyboardHeightDp ?? defaultKeyboardHeightDp,
      ),
    );
    final isImeEnabled = ref.watch(
      settingsProvider.select((s) => s.value?.isImeEnabled ?? false),
    );
    final isHapticsEnabled = ref.watch(isHapticsEnabledProvider);

    return Scaffold(
      body: SafeArea(
        child: ListView(
          padding: const .fromLTRB(20, 12, 20, 40),
          children: [
            Row(
              children: [
                Material(
                  color: colorScheme.surfaceContainer,
                  shape: CircleBorder(
                    side: BorderSide(color: colorScheme.outlineVariant),
                  ),
                  child: InkWell(
                    customBorder: const CircleBorder(),
                    onTap: () {
                      fireHaptic(ref, haptics.select);
                      Navigator.of(context).pop();
                    },
                    child: const SizedBox(
                      height: 48,
                      width: 48,
                      child: Icon(Icons.arrow_back_rounded),
                    ),
                  ),
                ),
                const SizedBox(width: 16),
                Text(
                  'Settings',
                  style: textTheme.headlineMedium?.copyWith(
                    fontWeight: .w600,
                    letterSpacing: -0.5,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 36),
            _BigSettingsCard(
              icon: Icons.folder_open_rounded,
              title: 'WhatsApp Media',
              subtitle: hasAccess
                  ? 'Connected to your Media folder'
                  : 'Grant access to load stickers & media',
              child: FilledButton(
                onPressed: _pickFolder,
                style: FilledButton.styleFrom(
                  minimumSize: const .fromHeight(54),
                  shape: const StadiumBorder(),
                ),
                child: Text(hasAccess ? 'Change folder' : 'Pick Media folder'),
              ),
            ),
            const SizedBox(height: 20),
            _BigSettingsCard(
              icon: Icons.keyboard_rounded,
              title: 'Sticker Keyboard',
              subtitle: isImeEnabled
                  ? 'Yolker Stickers is enabled'
                  : 'Enable Yolker Stickers to send inside chats',
              child: Row(
                children: [
                  Expanded(
                    child: FilledButton(
                      onPressed: () {
                        fireHaptic(ref, haptics.commit);
                        ref
                            .read(settingsProvider.notifier)
                            .openImeSettings()
                            .ignore();
                      },
                      style: FilledButton.styleFrom(
                        minimumSize: const .fromHeight(54),
                        shape: const StadiumBorder(),
                      ),
                      child: const Text('Keyboard settings'),
                    ),
                  ),
                  if (isImeEnabled) ...[
                    const SizedBox(width: 12),
                    Expanded(
                      child: OutlinedButton(
                        onPressed: () {
                          fireHaptic(ref, haptics.select);
                          ref
                              .read(settingsProvider.notifier)
                              .showImePicker()
                              .ignore();
                        },
                        style: OutlinedButton.styleFrom(
                          minimumSize: const .fromHeight(54),
                          shape: const StadiumBorder(),
                        ),
                        child: const Text('Switch'),
                      ),
                    ),
                  ],
                ],
              ),
            ),
            const SizedBox(height: 20),
            _BigSettingsCard(
              icon: Icons.height_rounded,
              title: 'Keyboard Height',
              subtitle: 'Adjust the sticker keyboard height in chats',
              trailing: Text(
                '$heightDp dp',
                style: textTheme.titleLarge?.copyWith(
                  color: colorScheme.primary,
                  fontWeight: .w600,
                  fontFeatures: const [.tabularFigures()],
                ),
              ),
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
            const SizedBox(height: 20),
            _BigSettingsCard(
              icon: Icons.vibration_rounded,
              title: 'Haptics',
              subtitle: 'Tactile feedback on taps, snaps, and sends',
              trailing: Switch(
                value: isHapticsEnabled,
                onChanged: (enabled) async {
                  await ref
                      .read(isHapticsEnabledProvider.notifier)
                      .setEnabled(enabled);
                  if (enabled) fireHaptic(ref, haptics.select);
                },
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _BigSettingsCard extends StatelessWidget {
  const new({
    required this.icon,
    required this.title,
    required this.subtitle,
    this.trailing,
    this.child,
  });

  final IconData icon;
  final String title;
  final String subtitle;
  final Widget? trailing;
  final Widget? child;

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;

    return DecoratedBox(
      decoration: BoxDecoration(
        color: colorScheme.surfaceContainer,
        borderRadius: const .all(.circular(28)),
        border: .all(color: colorScheme.outlineVariant),
      ),
      child: Padding(
        padding: const .all(24),
        child: Column(
          crossAxisAlignment: .stretch,
          children: [
            Row(
              children: [
                DecoratedBox(
                  decoration: BoxDecoration(
                    color: colorScheme.primaryContainer,
                    borderRadius: const .all(.circular(16)),
                  ),
                  child: SizedBox(
                    height: 48,
                    width: 48,
                    child: Icon(icon, color: colorScheme.onPrimaryContainer),
                  ),
                ),
                const SizedBox(width: 16),
                Expanded(
                  child: Column(
                    crossAxisAlignment: .start,
                    children: [
                      Text(
                        title,
                        style: textTheme.titleLarge?.copyWith(
                          fontWeight: .w600,
                        ),
                      ),
                      const SizedBox(height: 4),
                      Text(
                        subtitle,
                        style: textTheme.bodyMedium?.copyWith(
                          color: colorScheme.onSurfaceVariant,
                        ),
                      ),
                    ],
                  ),
                ),
                ?trailing,
              ],
            ),
            if (child != null) ...[const SizedBox(height: 24), child!],
          ],
        ),
      ),
    );
  }
}
