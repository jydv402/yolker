import 'package:flutter/services.dart';

import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';
import 'package:yolker/services/native_gateway.dart';

final class MethodChannelNativeGateway implements NativeGateway {
  new(this._channel);

  factory app() =>
      MethodChannelNativeGateway(const MethodChannel(_appChannelName));

  factory ime() =>
      MethodChannelNativeGateway(const MethodChannel(_imeChannelName));

  static const _appChannelName = 'com.jdmakes.yolker/native';
  static const _imeChannelName = 'com.jdmakes.yolker/ime';

  final MethodChannel _channel;
  final Map<String, String> _stagedPathsByUri = {};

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
  Future<Result<String, AppFailure>> pickMediaFolder() async {
    try {
      final raw = await _channel.invokeMapMethod<String, dynamic>(
        'pickMediaFolder',
      );
      final status = raw?['status'] as String?;
      final detail = raw?['detail'] as String?;
      return switch (status) {
        'ok' when raw?['uri'] is String => Ok(raw!['uri'] as String),
        'wrong_folder' => Err(WrongFolderFailure(detail)),
        'missing_subfolders' => Err(MissingSubfoldersFailure(detail)),
        'cancelled' => const Err(FolderCancelledFailure()),
        'permission_failed' => Err(PermissionFailure(detail)),
        _ => Err(PlatformIoFailure(detail)),
      };
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<Result<bool, AppFailure>> hasFolderAccess(String treeUri) async {
    try {
      final value = await _channel.invokeMethod<bool>('hasFolderAccess', {
        'treeUri': treeUri,
      });
      return Ok(value ?? false);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<Result<List<Sticker>, AppFailure>> listStickers(String treeUri) async {
    try {
      final raw = await _channel.invokeListMethod<Object?>('listStickers', {
        'treeUri': treeUri,
      });
      final stickers = <Sticker>[];
      if (raw != null) {
        for (final entry in raw) {
          if (entry is! Map) continue;
          final uri = entry['uri'];
          final name = entry['displayName'];
          final mod = entry['lastModifiedMs'];
          if (uri is String && name is String && mod is int) {
            stickers.add(
              Sticker(uri: uri, displayName: name, lastModifiedMs: mod),
            );
          }
        }
      }
      return Ok(stickers);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<Result<List<MediaFile>, AppFailure>> listMedia(
    String treeUri,
    MediaFolder folder,
  ) async {
    try {
      final raw = await _channel.invokeListMethod<Object?>('listMedia', {
        'treeUri': treeUri,
        'folder': folder.channelName,
      });
      final items = <MediaFile>[];
      if (raw != null) {
        for (final entry in raw) {
          if (entry is! Map) continue;
          final uri = entry['uri'];
          final name = entry['displayName'];
          final kindRaw = entry['kind'];
          final size = entry['sizeBytes'];
          final mod = entry['lastModifiedMs'];
          final group = entry['groupLabel'];
          if (uri is! String ||
              name is! String ||
              size is! int ||
              mod is! int) {
            continue;
          }
          final kind = switch (kindRaw) {
            'image' => MediaKind.image,
            'video' => MediaKind.video,
            'audio' => MediaKind.audio,
            _ => MediaKind.image,
          };
          items.add(
            MediaFile(
              uri: uri,
              displayName: name,
              kind: kind,
              sizeBytes: size,
              lastModifiedMs: mod,
              groupLabel: group is String ? group : '',
            ),
          );
        }
      }
      return Ok(items);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<Result<String, AppFailure>> stageMedia(String uri, String ext) async {
    final cached = _stagedPathsByUri[uri];
    if (cached != null) return Ok(cached);
    try {
      final path = await _channel.invokeMethod<String>('stageMedia', {
        'uri': uri,
        'ext': ext,
      });
      if (path == null || path.isEmpty) {
        return const Err(FileUnavailableFailure());
      }
      _stagedPathsByUri[uri] = path;
      return Ok(path);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<Result<String, AppFailure>> stageSticker(String uri) async {
    final cached = _stagedPathsByUri[uri];
    if (cached != null) return Ok(cached);
    try {
      final path = await _channel.invokeMethod<String>('stageSticker', {
        'uri': uri,
      });
      if (path == null || path.isEmpty) {
        return const Err(FileUnavailableFailure());
      }
      _stagedPathsByUri[uri] = path;
      return Ok(path);
    } on PlatformException catch (e) {
      return Err(PlatformIoFailure(e.message));
    }
  }

  @override
  Future<void> prewarmSticker(String uri) =>
      _channel.invokeMethod<void>('prewarmSticker', {'uri': uri});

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
      _channel.invokeMethod<void>('openImeSettings');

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
  Future<Result<void, AppFailure>> commitSticker(String uri) =>
      _commit('commitSticker', uri);

  @override
  Future<Result<void, AppFailure>> commitStickerAsGif(String uri) =>
      _commit('commitStickerAsGif', uri);

  Future<Result<void, AppFailure>> _commit(String method, String uri) async {
    try {
      final outcome = await _channel.invokeMethod<String>(method, {'uri': uri});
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
