import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:just_audio/just_audio.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/features/media/presentation/media_notifier.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/widgets/category_strip.dart';

class VoiceNotesScreen extends ConsumerStatefulWidget {
  const new({super.key});

  @override
  ConsumerState<VoiceNotesScreen> createState() => _VoiceNotesScreenState();
}

class _VoiceNotesScreenState extends ConsumerState<VoiceNotesScreen> {
  final AudioPlayer _player = AudioPlayer();
  StreamSubscription<PlayerState>? _playerSub;
  StreamSubscription<Duration>? _posSub;
  StreamSubscription<Duration?>? _durSub;

  int _selectedTab = 0;
  String? _activeUri;
  bool _isPlaying = false;
  Duration _position = .zero;
  Duration _duration = .zero;

  @override
  void initState() {
    super.initState();
    _playerSub = _player.playerStateStream.listen((state) {
      if (!mounted) return;
      if (state.processingState == .completed) {
        _player.seek(.zero).ignore();
        _player.pause().ignore();
        setState(() => _isPlaying = false);
      } else {
        setState(() => _isPlaying = state.playing);
      }
    });
    _posSub = _player.positionStream.listen((pos) {
      if (mounted) setState(() => _position = pos);
    });
    _durSub = _player.durationStream.listen((dur) {
      if (mounted && dur != null) setState(() => _duration = dur);
    });
  }

  @override
  void dispose() {
    _playerSub?.cancel().ignore();
    _posSub?.cancel().ignore();
    _durSub?.cancel().ignore();
    _player.dispose().ignore();
    super.dispose();
  }

  Future<void> _togglePlay(MediaFile item) async {
    final haptics = HapticTheme.of(context);
    fireHaptic(ref, haptics.select);
    if (_activeUri == item.uri) {
      if (_isPlaying) {
        await _player.pause();
      } else {
        await _player.play();
      }
      return;
    }

    setState(() {
      _activeUri = item.uri;
      _position = .zero;
      _duration = .zero;
    });
    final staged = await ref
        .read(nativeGatewayProvider)
        .stageMedia(item.uri, item.extension);
    if (!mounted || _activeUri != item.uri) return;
    switch (staged) {
      case Ok(:final value):
        try {
          await _player.setFilePath(value);
          await _player.play();
        } on Exception {
          if (mounted) setState(() => _activeUri = null);
        }
      case Err():
        if (mounted) setState(() => _activeUri = null);
    }
  }

  static String _buildSubtitle(MediaFile item) {
    final kb = (item.sizeBytes / 1024).toStringAsFixed(1);
    return item.groupLabel.isNotEmpty
        ? '$kb KB • ${item.groupLabel}'
        : '$kb KB';
  }

  static String _formatDuration(Duration d) {
    final m = d.inMinutes;
    final s = d.inSeconds.remainder(60).toString().padLeft(2, '0');
    return '$m:$s';
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final asyncState = ref.watch(mediaProvider(.voiceNotes));
    final all = asyncState.value?.items ?? const <MediaFile>[];
    final weeks = asyncState.value?.weekGroups ?? const <(String, int)>[];

    final tabs = [
      CategoryTab(label: 'All', count: all.length),
      for (final (label, count) in weeks)
        CategoryTab(label: label, count: count),
    ];
    final clampedTab = _selectedTab < tabs.length ? _selectedTab : 0;
    final visible = clampedTab == 0
        ? all
        : all.where((m) => m.groupLabel == tabs[clampedTab].label).toList();

    return Column(
      children: [
        CategoryStrip(
          tabs: tabs,
          selectedIndex: clampedTab,
          onSelect: (index) => setState(() => _selectedTab = index),
        ),
        const SizedBox(height: 8),
        Expanded(
          child: switch (asyncState) {
            AsyncLoading() => const Center(child: CircularProgressIndicator()),
            AsyncError(:final error) => Center(
              child: Text('Failed to load: $error'),
            ),
            AsyncData(:final value) when !value.hasFolderAccess => const Center(
              child: Padding(
                padding: .all(32),
                child: Text(
                  'Connect your WhatsApp Media folder in Settings.',
                  textAlign: .center,
                ),
              ),
            ),
            AsyncData() when visible.isEmpty => const Center(
              child: Text('No voice notes found.'),
            ),
            AsyncData() => RefreshIndicator(
              onRefresh: () =>
                  ref.read(mediaProvider(.voiceNotes).notifier).refresh(),
              child: ListView.separated(
                padding: const .fromLTRB(16, 4, 16, 108),
                itemCount: visible.length,
                separatorBuilder: (_, _) => const SizedBox(height: 10),
                itemBuilder: (_, index) {
                  final item = visible[index];
                  final isCurrent = _activeUri == item.uri;
                  final isItemPlaying = isCurrent && _isPlaying;
                  final maxMs = _duration.inMilliseconds > 0
                      ? _duration.inMilliseconds
                      : 1;
                  final posMs = _position.inMilliseconds.clamp(0, maxMs);

                  return DecoratedBox(
                    key: ValueKey(item.uri),
                    decoration: BoxDecoration(
                      color: colorScheme.surfaceContainer,
                      borderRadius: const .all(.circular(24)),
                      border: .all(
                        color: isCurrent
                            ? colorScheme.primary
                            : colorScheme.outlineVariant,
                      ),
                    ),
                    child: Padding(
                      padding: const .symmetric(horizontal: 14, vertical: 12),
                      child: Column(
                        mainAxisSize: .min,
                        children: [
                          Row(
                            children: [
                              IconButton.filled(
                                onPressed: () => _togglePlay(item).ignore(),
                                icon: Icon(
                                  isItemPlaying
                                      ? Icons.pause_rounded
                                      : Icons.play_arrow_rounded,
                                ),
                              ),
                              const SizedBox(width: 10),
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: .start,
                                  children: [
                                    Text(
                                      item.displayName,
                                      maxLines: 1,
                                      overflow: .ellipsis,
                                      style: textTheme.bodyMedium?.copyWith(
                                        fontWeight: .w500,
                                      ),
                                    ),
                                    Text(
                                      _buildSubtitle(item),
                                      style: textTheme.labelSmall?.copyWith(
                                        color: colorScheme.onSurfaceVariant,
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                              if (isCurrent)
                                Text(
                                  _formatDuration(_position),
                                  style: textTheme.labelSmall?.copyWith(
                                    color: colorScheme.primary,
                                    fontFeatures: const [.tabularFigures()],
                                  ),
                                ),
                            ],
                          ),
                          if (isCurrent)
                            Slider(
                              value: posMs.toDouble(),
                              max: maxMs.toDouble(),
                              onChanged: _duration.inMilliseconds > 0
                                  ? (v) => _player
                                        .seek(Duration(milliseconds: v.round()))
                                        .ignore()
                                  : null,
                            ),
                        ],
                      ),
                    ),
                  );
                },
              ),
            ),
          },
        ),
      ],
    );
  }
}
