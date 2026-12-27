// GENERATED CODE - DO NOT MODIFY BY HAND

part of 'stickers_notifier.dart';

// **************************************************************************
// RiverpodGenerator
// **************************************************************************

// GENERATED CODE - DO NOT MODIFY BY HAND
// ignore_for_file: type=lint, type=warning

@ProviderFor(StickersNotifier)
final stickersProvider = StickersNotifierProvider._();

final class StickersNotifierProvider
    extends $AsyncNotifierProvider<StickersNotifier, StickersState> {
  StickersNotifierProvider._()
    : super(
        from: null,
        argument: null,
        retry: null,
        name: r'stickersProvider',
        isAutoDispose: true,
        dependencies: null,
        $allTransitiveDependencies: null,
      );

  @override
  String debugGetCreateSourceHash() => _$stickersNotifierHash();

  @$internal
  @override
  StickersNotifier create() => StickersNotifier();
}

String _$stickersNotifierHash() => r'8a5b9a09a8fe1c34a89c540907ae733047a4f93c';

abstract class _$StickersNotifier extends $AsyncNotifier<StickersState> {
  FutureOr<StickersState> build();
  @$mustCallSuper
  @override
  WhenComplete runBuild() {
    final ref = this.ref as $Ref<AsyncValue<StickersState>, StickersState>;
    final element =
        ref.element
            as $ClassProviderElement<
              AnyNotifier<AsyncValue<StickersState>, StickersState>,
              AsyncValue<StickersState>,
              Object?,
              Object?
            >;
    return element.handleCreate(ref, build);
  }
}
