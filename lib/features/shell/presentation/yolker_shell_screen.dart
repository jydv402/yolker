import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/app_destination.dart';
import 'package:yolker/features/packs/presentation/packs_screen.dart';
import 'package:yolker/features/settings/presentation/settings_screen.dart';
import 'package:yolker/features/statuses/presentation/statuses_screen.dart';
import 'package:yolker/features/stickers/presentation/stickers_screen.dart';
import 'package:yolker/features/video_notes/presentation/video_notes_screen.dart';
import 'package:yolker/features/voice_notes/presentation/voice_notes_screen.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/theme/motion_tokens.dart';
import 'package:yolker/widgets/yolker_floating_nav_bar.dart';

class YolkerShellScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<YolkerShellScreen> createState() => _YolkerShellScreenState();
}

class _YolkerShellScreenState extends ConsumerState<YolkerShellScreen> {
  AppDestination _destination = .stickers;

  void _selectDestination(AppDestination next) {
    if (_destination == next) return;
    fireHaptic(ref, HapticTheme.of(context).select);
    setState(() => _destination = next);
  }

  void _openSettings() {
    fireHaptic(ref, HapticTheme.of(context).select);
    Navigator.of(context)
        .push(MaterialPageRoute<void>(builder: (_) => const SettingsScreen()))
        .ignore();
  }

  @override
  Widget build(BuildContext context) {
    final transitionDuration = MotionTokens.resolve(
      context,
      MotionTokens.medium,
    );

    return Scaffold(
      floatingActionButtonLocation: .centerFloat,
      floatingActionButton: YolkerFloatingNavBar(
        current: _destination,
        onSelect: _selectDestination,
        onOpenSettings: _openSettings,
      ),
      body: SafeArea(
        bottom: false,
        child: Padding(
          padding: const .only(top: 10),
          child: AnimatedSwitcher(
            duration: transitionDuration,
            child: switch (_destination) {
              .stickers => const StickersScreen(key: ValueKey('dest_stickers')),
              .packs => const PacksScreen(key: ValueKey('dest_packs')),
              .statuses => const StatusesScreen(key: ValueKey('dest_statuses')),
              .voiceNotes => const VoiceNotesScreen(
                key: ValueKey('dest_voice_notes'),
              ),
              .videoNotes => const VideoNotesScreen(
                key: ValueKey('dest_video_notes'),
              ),
            },
          ),
        ),
      ),
    );
  }
}
