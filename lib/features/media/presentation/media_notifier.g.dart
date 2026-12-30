// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'media_notifier.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning

@ProviderFor(MediaNotifier)
final mediaProvider = MediaNotifierFamily._();

final class MediaNotifierProvider
    extends $AsyncNotifierProvider<MediaNotifier, MediaFolderState> {
  MediaNotifierProvider._({
    required MediaNotifierFamily super.from,
    required MediaFolder super.argument,
  }) : super(
         retry: null,
         name: r'mediaProvider',
         isAutoDispose: true,
         dependencies: null,
         $allTransitiveDependencies: null,
       );

  @override
  String debugGetCreateSourceHash() => _$mediaNotifierHash();

  @override
  String toString() {
    return r'mediaProvider'
        ''
        '($argument)';
  }

  @$internal
  @override
  MediaNotifier create() => MediaNotifier();

  @override
  bool operator ==(Object other) {
    return other is MediaNotifierProvider && other.argument == argument;
  }

  @override
  int get hashCode {
    return argument.hashCode;
  }
}

String _$mediaNotifierHash() => r'7425d0fde11cfc89640b724c349672a4f7c982e6';

final class MediaNotifierFamily extends $Family
    with
        $ClassFamilyOverride<
          MediaNotifier,
          AsyncValue<MediaFolderState>,
          MediaFolderState,
          FutureOr<MediaFolderState>,
          MediaFolder
        > {
  MediaNotifierFamily._()
    : super(
        retry: null,
        name: r'mediaProvider',
        dependencies: null,
        $allTransitiveDependencies: null,
        isAutoDispose: true,
      );

  MediaNotifierProvider call(MediaFolder folder) =>
      MediaNotifierProvider._(argument: folder, from: this);

  @override
  String toString() => r'mediaProvider';
}

abstract class _$MediaNotifier extends $AsyncNotifier<MediaFolderState> {
  late final _$args = ref.$arg as MediaFolder;
  MediaFolder get folder => _$args;

  FutureOr<MediaFolderState> build(MediaFolder folder);
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref =
        this.ref as $Ref<AsyncValue<MediaFolderState>, MediaFolderState>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<AsyncValue<MediaFolderState>, MediaFolderState>,
              AsyncValue<MediaFolderState>,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, () => build(_$args));
  }
}
