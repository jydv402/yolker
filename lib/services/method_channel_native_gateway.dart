import 'package:android_intent_plus/android_intent.dart';
import 'package:flutter/services.dart';

import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/services/native_gateway.dart';
import 'package:yolker/services/saf_media_service.dart';
import 'package:yolker/services/sticker_normalizer_service.dart';

final class MethodChannelNativeGateway implements NativeGateway {
  new(
    this._channel, {
    SafMediaService? safMediaService,
    StickerNormalizerService? normalizerService,
  }) : _saf = safMediaService ?? SafMediaService(),
       _normalizer =
           normalizerService ??
           StickerNormalizerService(safMediaService ?? SafMediaService());

  factory app() =>
      MethodChannelNativeGateway(const MethodChannel(_appChannelName));

  factory ime() =>
      MethodChannelNativeGateway(const MethodChannel(_imeChannelName));

  static const _appChannelName = 'com.jdmakes.yolker/native';
  static const _imeChannelName = 'com.jdmakes.yolker/ime';
  static const _mimeWaSticker = 'image/webp.wasticker';
  static const _mimeGif = 'image/gif';

  final MethodChannel _channel;
  final SafMediaService _saf;
  final StickerNormalizerService _normalizer;

  @override
  void setOnShowHandler(void Function({required bool supportsGif})? onShow) {
    if (onShow == null) {
      _channel.setMethodCallHandler(null);
      return;
    }
    _channel.setMethodCallHandler((call) async {
      if (call.method == 'onShow') {
        final args = call.arguments;
        final supportsGif = args is Map && args['supportsGif'] == true;
        onShow(supportsGif: supportsGif);
      }
    });
  }

  @override
  Future<Result<String, AppFailure>> pickMediaFolder() =>
      _saf.pickMediaFolder();

  @override
  Future<Result<bool, AppFailure>> hasFolderAccess(String treeUri) =>
      _saf.hasFolderAccess(treeUri);

  @override
  Future<Result<List<Sticker>, AppFailure>> listStickers(String treeUri) =>
      _saf.listStickers(treeUri);

  @override
  Future<Result<List<MediaFile>, AppFailure>> listMedia(
    String treeUri,
    MediaFolder folder,
  ) => _saf.listMedia(treeUri, folder);

  @override
  Future<Result<String, AppFailure>> stageSticker(String uri) =>
      _saf.stageSticker(uri);

  @override
  Future<Result<String, AppFailure>> stageMedia(String uri, String ext) =>
      _saf.stageMedia(uri, ext);

  @override
  Future<void> prewarmSticker(String uri) => _normalizer.prewarm(uri);

  @override
  Future<Result<bool, AppFailure>> checkImeEnabled() async {
    try {
      final value = await _channel.invokeMethod<bool>('isImeEnabled');
      return Ok(value ?? false);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<void> openImeSettings() =>
      const AndroidIntent(action: 'android.settings.INPUT_METHOD_SETTINGS')
          .launch();

  @override
  Future<void> showImePicker() => _channel.invokeMethod<void>('showImePicker');

  @override
  Future<bool> checkSupportsGif() async {
    try {
      final value = await _channel.invokeMethod<bool>('supportsGif');
      return value ?? false;
    } on PlatformException {
      return false;
    }
  }

  @override
  Future<Result<void, AppFailure>> commitSticker(String uri) async {
    final targetMime = await _resolveTargetStickerMime();
    if (targetMime == null) return const Err(UnsupportedFieldFailure());

    final staged = await _saf.stageForCommit(uri);
    final String stagedPath;
    switch (staged) {
      case Ok(:final value):
        stagedPath = value;
      case Err(:final failure):
        return Err(failure);
    }
    final finalPath = targetMime == _mimeWaSticker
        ? await _normalizer.getOrNormalizeForCommit(uri, stagedPath)
        : stagedPath;
    return await _commitFile(
      path: finalPath,
      mimeType: targetMime,
      label: 'Sticker',
    );
  }

  @override
  Future<Result<void, AppFailure>> commitStickerAsGif(String uri) async {
    if (!await checkSupportsGif()) {
      return const Err(UnsupportedFieldFailure());
    }
    final staged = await _saf.stageForCommit(uri);
    final String stagedPath;
    switch (staged) {
      case Ok(:final value):
        stagedPath = value;
      case Err(:final failure):
        return Err(failure);
    }
    final gifPath = await _normalizer.convertToGifForCommit(uri, stagedPath);
    if (gifPath == null) return const Err(FileUnavailableFailure());
    return await _commitFile(
      path: gifPath,
      mimeType: _mimeGif,
      label: 'Sticker GIF',
    );
  }

  Future<String?> _resolveTargetStickerMime() async {
    try {
      return await _channel.invokeMethod<String>('targetStickerMime');
    } on PlatformException {
      return null;
    }
  }

  Future<Result<void, AppFailure>> _commitFile({
    required String path,
    required String mimeType,
    required String label,
  }) async {
    try {
      final outcome = await _channel.invokeMethod<String>('commitFile', {
        'path': path,
        'mimeType': mimeType,
        'label': label,
      });
      return switch (outcome) {
        'committed' => const Ok(null),
        'unsupported' => const Err(UnsupportedFieldFailure()),
        'rejected' => const Err(CommitRejectedFailure()),
        'file_unavailable' => const Err(FileUnavailableFailure()),
        _ => const Err(PlatformIoFailure()),
      };
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<void> switchKeyboard() =>
      _channel.invokeMethod<void>('switchKeyboard');

  @override
  Future<void> openApp() => _channel.invokeMethod<void>('openApp');
}
