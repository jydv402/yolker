import 'dart:async';
import 'dart:io';
import 'dart:isolate';

import 'package:audio_metadata_reader/audio_metadata_reader.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:just_audio/just_audio.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/date_grouping.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/features/media/presentation/media_notifier.dart';
import 'package:yolker/services/media_caches.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/widgets/floating_category_pills.dart';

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

  final Set<String> _requestedDurationUris = {};

  int _selectedTab = 0;
  bool _sortOldest = false;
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
      if (!mounted || dur == null) return;
      final activeUri = _activeUri;
      if (activeUri != null && dur > .zero) {
        ref
            .read(voiceNoteDurationsProvider.notifier)
            .setDuration(activeUri, dur);
      }
      setState(() => _duration = dur);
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

  void _requestDuration(MediaFile item) {
    if (ref.read(voiceNoteDurationsProvider).containsKey(item.uri) ||
        !_requestedDurationUris.add(item.uri)) {
      return;
    }
    ref
        .read(voiceDurationPoolProvider)
        .withResource(() => _loadDuration(item))
        .ignore();
  }

  Future<void> _loadDuration(MediaFile item) async {
    if (!mounted) return;
    final staged = await ref
        .read(mediaCacheServiceProvider)
        .stageMedia(item.uri, item.extension);
    if (!mounted) return;
    if (staged case Ok(:final value)) {
      final parsed = await Isolate.run(() => _readDuration(value));
      if (!mounted || parsed == null) return;
      ref
          .read(voiceNoteDurationsProvider.notifier)
          .setDuration(item.uri, parsed);
    }
  }

  static Duration? _readDuration(String path) {
    try {
      return readMetadata(File(path)).duration;
    } on Exception {
      return null;
    }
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
      _duration = ref.read(voiceNoteDurationsProvider)[item.uri] ?? .zero;
    });
    final staged = await ref
        .read(mediaCacheServiceProvider)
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

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final asyncState = ref.watch(mediaProvider(.voiceNotes));
    final durationsByUri = ref.watch(voiceNoteDurationsProvider);
    final all = asyncState.value?.items ?? const <MediaFile>[];
    final months =
        asyncState.value?.monthGroups ?? const <(int, String, int)>[];

    final tabs = [
      CategoryTab(label: 'Newest', count: all.length),
      CategoryTab(label: 'Oldest', count: all.length),
      for (final (_, label, count) in months)
        CategoryTab(label: label, count: count),
    ];
    final clampedTab = _selectedTab < tabs.length ? _selectedTab : 0;
    final visible =
        (clampedTab < 2
              ? [...all]
              : all
                    .where(
                      (m) =>
                          monthKeyFromMs(m.lastModifiedMs) ==
                          months[clampedTab - 2].$1,
                    )
                    .toList())
          ..sort(
            (a, b) => _sortOldest
                ? a.lastModifiedMs.compareTo(b.lastModifiedMs)
                : b.lastModifiedMs.compareTo(a.lastModifiedMs),
          );
    final rows = <Object>[
      for (final (label, items) in groupMediaByDay(visible)) ...[
        label,
        ...items,
      ],
    ];

    final topInset = FloatingCategoryShell.topInsetOf(context);

    return FloatingCategoryShell(
      tabs: tabs,
      selectedIndex: clampedTab,
      onSelect: (index) => setState(() {
        _selectedTab = index;
        if (index == 0) _sortOldest = false;
        if (index == 1) _sortOldest = true;
      }),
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
          edgeOffset: topInset,
          onRefresh: () =>
              ref.read(mediaProvider(.voiceNotes).notifier).refresh(),
          child: ListView.builder(
            padding: EdgeInsetsDirectional.fromSTEB(16, topInset, 16, 108),
            itemCount: rows.length,
            itemBuilder: (_, index) {
              final row = rows[index];
              if (row is String) {
                return Padding(
                  padding: EdgeInsetsDirectional.fromSTEB(
                    4,
                    index == 0 ? 4 : 14,
                    4,
                    8,
                  ),
                  child: Text(
                    row,
                    style: textTheme.labelLarge?.copyWith(
                      fontWeight: .w600,
                      color: colorScheme.onSurfaceVariant,
                    ),
                  ),
                );
              }
              final item = row as MediaFile;
              final isCurrent = _activeUri == item.uri;
              final totalDuration = isCurrent && _duration > .zero
                  ? _duration
                  : durationsByUri[item.uri];

              return Padding(
                padding: const .only(bottom: 10),
                child: _VoiceNoteCard(
                  key: ValueKey(item.uri),
                  item: item,
                  isCurrent: isCurrent,
                  isPlaying: isCurrent && _isPlaying,
                  position: isCurrent ? _position : .zero,
                  playerDuration: isCurrent ? _duration : .zero,
                  totalDuration: totalDuration,
                  onRequestDuration: () => _requestDuration(item),
                  onTogglePlay: () => _togglePlay(item).ignore(),
                  onSeek: (duration) => _player.seek(duration).ignore(),
                ),
              );
            },
          ),
        ),
      },
    );
  }
}

class _VoiceNoteCard extends StatefulWidget {
  const new({
    required this.item,
    required this.isCurrent,
    required this.isPlaying,
    required this.position,
    required this.playerDuration,
    required this.totalDuration,
    required this.onRequestDuration,
    required this.onTogglePlay,
    required this.onSeek,
    super.key,
  });

  final MediaFile item;
  final bool isCurrent;
  final bool isPlaying;
  final Duration position;
  final Duration playerDuration;
  final Duration? totalDuration;
  final VoidCallback onRequestDuration;
  final VoidCallback onTogglePlay;
  final ValueChanged<Duration> onSeek;

  @override
  State<_VoiceNoteCard> createState() => _VoiceNoteCardState();
}

class _VoiceNoteCardState extends State<_VoiceNoteCard> {
  @override
  void initState() {
    super.initState();
    widget.onRequestDuration();
  }

  @override
  void didUpdateWidget(_VoiceNoteCard oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.item.uri != widget.item.uri) {
      widget.onRequestDuration();
    }
  }

  static String _buildSubtitle(MediaFile item) {
    final kb = (item.sizeBytes / 1024).toStringAsFixed(1);
    return '$kb KB • ${formatDayHeader(item.lastModifiedMs)}';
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
    final total = widget.totalDuration;
    final maxMs = widget.playerDuration.inMilliseconds > 0
        ? widget.playerDuration.inMilliseconds
        : 1;
    final posMs = widget.position.inMilliseconds.clamp(0, maxMs);

    final durationLabel = widget.isCurrent
        ? (total != null && total > .zero
              ? '${_formatDuration(widget.position)} / ${_formatDuration(total)}'
              : _formatDuration(widget.position))
        : (total != null ? _formatDuration(total) : null);

    return DecoratedBox(
      decoration: BoxDecoration(
        color: colorScheme.surfaceContainer,
        borderRadius: const .all(.circular(24)),
        border: .all(
          color: widget.isCurrent
              ? colorScheme.primary
              : colorScheme.outlineVariant,
        ),
      ),
      child: Padding(
        padding: const EdgeInsetsDirectional.symmetric(
          horizontal: 14,
          vertical: 12,
        ),
        child: Column(
          mainAxisSize: .min,
          children: [
            Row(
              children: [
                IconButton.filled(
                  onPressed: widget.onTogglePlay,
                  icon: Icon(
                    widget.isPlaying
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
                        widget.item.displayName,
                        maxLines: 1,
                        overflow: .ellipsis,
                        style: textTheme.bodyMedium?.copyWith(
                          fontWeight: .w500,
                        ),
                      ),
                      Text(
                        _buildSubtitle(widget.item),
                        style: textTheme.labelSmall?.copyWith(
                          color: colorScheme.onSurfaceVariant,
                        ),
                      ),
                    ],
                  ),
                ),
                if (durationLabel != null) ...[
                  const SizedBox(width: 8),
                  Text(
                    durationLabel,
                    style: textTheme.labelSmall?.copyWith(
                      color: widget.isCurrent
                          ? colorScheme.primary
                          : colorScheme.onSurfaceVariant,
                      fontFeatures: const [.tabularFigures()],
                    ),
                  ),
                ],
              ],
            ),
            if (widget.isCurrent)
              Slider(
                value: posMs.toDouble(),
                max: maxMs.toDouble(),
                onChanged: widget.playerDuration.inMilliseconds > 0
                    ? (v) => widget.onSeek(Duration(milliseconds: v.round()))
                    : null,
              ),
          ],
        ),
      ),
    );
  }
}
