import 'package:flutter/foundation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/date_grouping.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';

part 'media_notifier.g.dart';

@immutable
class MediaFolderState {
  const new({
    required this.hasFolderAccess,
    required this.items,
    required this.monthGroups,
    this.errorMessage,
  });

  final bool hasFolderAccess;
  final List<MediaFile> items;
  final List<(int, String, int)> monthGroups;
  final String? errorMessage;

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is MediaFolderState &&
          other.hasFolderAccess == hasFolderAccess &&
          other.errorMessage == errorMessage &&
          other.items.length == items.length &&
          (items.isEmpty || other.items.first == items.first);

  @override
  int get hashCode => Object.hash(hasFolderAccess, errorMessage, items.length);
}

@riverpod
class MediaNotifier extends _$MediaNotifier {
  @override
  Future<MediaFolderState> build(MediaFolder folder) => _load(folder);

  Future<MediaFolderState> _load(MediaFolder folder) async {
    final prefs = ref.read(prefsRepositoryProvider);
    final gateway = ref.read(nativeGatewayProvider);
    final treeUri = prefs.mediaTreeUri;
    if (treeUri == null || treeUri.isEmpty) {
      return const MediaFolderState(
        hasFolderAccess: false,
        items: [],
        monthGroups: [],
      );
    }
    final access = await gateway.hasFolderAccess(treeUri);
    final hasAccess = switch (access) {
      Ok(:final value) => value,
      Err() => false,
    };
    if (!hasAccess) {
      return const MediaFolderState(
        hasFolderAccess: false,
        items: [],
        monthGroups: [],
      );
    }
    final result = await gateway.listMedia(treeUri, folder);
    return switch (result) {
      Ok(:final value) => MediaFolderState(
        hasFolderAccess: true,
        items: value,
        monthGroups: deriveMonthGroups(value),
      ),
      Err(:final failure) => MediaFolderState(
        hasFolderAccess: true,
        items: const [],
        monthGroups: const [],
        errorMessage: failure.userMessage,
      ),
    };
  }

  Future<void> refresh() async {
    state = const AsyncLoading();
    final next = await _load(folder);
    if (!ref.mounted) return;
    state = AsyncData(next);
  }
}
