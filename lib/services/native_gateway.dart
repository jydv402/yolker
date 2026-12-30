import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/media_file.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/core/sticker.dart';

abstract interface class NativeGateway {
  Future<Result<String, AppFailure>> pickMediaFolder();
  Future<Result<bool, AppFailure>> hasFolderAccess(String treeUri);
  Future<Result<List<Sticker>, AppFailure>> listStickers(String treeUri);
  Future<Result<List<MediaFile>, AppFailure>> listMedia(
    String treeUri,
    MediaFolder folder,
  );
  Future<Result<String, AppFailure>> stageSticker(String uri);
  Future<Result<String, AppFailure>> stageMedia(String uri, String ext);
  Future<void> prewarmSticker(String uri);
  Future<Result<bool, AppFailure>> checkImeEnabled();
  Future<void> openImeSettings();
  Future<void> showImePicker();
  Future<bool> checkSupportsGif();
  Future<Result<void, AppFailure>> commitSticker(String uri);
  Future<Result<void, AppFailure>> commitStickerAsGif(String uri);
  Future<void> switchKeyboard();
  Future<void> openApp();
  void setOnShowHandler(void Function({required bool supportsGif})? onShow);
}
