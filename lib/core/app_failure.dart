sealed class AppFailure {
  const new(this.code, [this.detail]);

  final String code;
  final String? detail;

  String get userMessage => switch (this) {
    WrongFolderFailure() => 'Select your WhatsApp "Media" folder instead.',
    MissingSubfoldersFailure() =>
      'This folder has no WhatsApp Stickers/Media subfolders.',
    FolderCancelledFailure() => 'Folder selection cancelled.',
    PermissionFailure() => 'Permission to read WhatsApp Media was denied.',
    UnsupportedFieldFailure() => "This field doesn't accept WebP stickers.",
    CommitRejectedFailure() => "Couldn't insert sticker here.",
    FileUnavailableFailure() => 'Sticker file could not be read.',
    PlatformIoFailure(:final detail) => detail ?? 'Unexpected storage error.',
    DuplicatePackNameFailure() => 'A pack with that name already exists.',
    StorageFailure(:final detail) => detail ?? 'Could not save sticker data.',
  };
}

final class WrongFolderFailure extends AppFailure {
  const new([String? detail]) : super('wrong_folder', detail);
}

final class MissingSubfoldersFailure extends AppFailure {
  const new([String? detail]) : super('missing_subfolders', detail);
}

final class FolderCancelledFailure extends AppFailure {
  const new() : super('cancelled');
}

final class PermissionFailure extends AppFailure {
  const new([String? detail]) : super('permission_failed', detail);
}

final class UnsupportedFieldFailure extends AppFailure {
  const new() : super('unsupported');
}

final class CommitRejectedFailure extends AppFailure {
  const new() : super('rejected');
}

final class FileUnavailableFailure extends AppFailure {
  const new() : super('file_unavailable');
}

final class PlatformIoFailure extends AppFailure {
  const new([String? detail]) : super('io_error', detail);
}

final class DuplicatePackNameFailure extends AppFailure {
  const new([String? detail]) : super('duplicate_pack_name', detail);
}

final class StorageFailure extends AppFailure {
  const new([String? detail]) : super('storage_error', detail);
}
