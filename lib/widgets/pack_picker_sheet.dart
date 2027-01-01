import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:yolker/app_providers.dart';
import 'package:yolker/core/app_failure.dart';
import 'package:yolker/core/result.dart';
import 'package:yolker/theme/haptic_theme.dart';
import 'package:yolker/widgets/pack_name_dialog.dart';

/// Bottom sheet for assigning one sticker (exact sync) or multiple selected
/// stickers (bulk add) to custom packs, with inline pack creation.
class PackPickerSheet extends ConsumerStatefulWidget {
  const new({required this.stickerKeys, required this.isBulkMode, super.key});

  final List<String> stickerKeys;
  final bool isBulkMode;

  static Future<bool> show(
    BuildContext context, {
    required List<String> stickerKeys,
    required bool isBulkMode,
  }) async {
    final result = await showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: (_) =>
          PackPickerSheet(stickerKeys: stickerKeys, isBulkMode: isBulkMode),
    );
    return result ?? false;
  }

  @override
  ConsumerState<PackPickerSheet> createState() => _PackPickerSheetState();
}

class _PackPickerSheetState extends ConsumerState<PackPickerSheet> {
  Set<String>? _selectedPackIds;
  bool _isSaving = false;
  String? _errorMessage;

  Future<void> _createPackInline() async {
    final haptics = HapticTheme.of(context);
    final repo = ref.read(stickerLibraryRepositoryProvider);
    String? createdId;
    final created = await PackNameDialog.show(
      context,
      title: 'New pack',
      confirmLabel: 'Create',
      onSubmit: (name) async {
        final result = await repo.createPack(name);
        return switch (result) {
          Ok(:final value) => () {
            createdId = value;
            return null;
          }(),
          Err(:final failure) => failure,
        };
      },
    );
    if (!mounted || !created || createdId == null) return;
    fireHaptic(ref, haptics.success);
    setState(() {
      _selectedPackIds = {...?_selectedPackIds, createdId!};
    });
  }

  Future<void> _save(Set<String> effectiveSelection) async {
    if (_isSaving) return;
    setState(() {
      _isSaving = true;
      _errorMessage = null;
    });
    final haptics = HapticTheme.of(context);
    final navigator = Navigator.of(context);
    final repo = ref.read(stickerLibraryRepositoryProvider);

    Result<void, AppFailure> lastResult = const Ok(null);
    if (widget.isBulkMode) {
      for (final packId in effectiveSelection) {
        final result = await repo.addStickersToPack(packId, widget.stickerKeys);
        if (result is Err<void, AppFailure>) {
          lastResult = result;
          break;
        }
      }
    } else {
      lastResult = await repo.setStickerPacks(
        widget.stickerKeys.first,
        effectiveSelection,
      );
    }

    if (!mounted) return;
    switch (lastResult) {
      case Ok():
        fireHaptic(ref, haptics.success);
        navigator.pop(true);
      case Err(:final failure):
        fireHaptic(ref, haptics.reject);
        setState(() {
          _isSaving = false;
          _errorMessage = failure.userMessage;
        });
    }
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    final packsAsync = ref.watch(stickerPacksProvider);
    final initialIds = widget.isBulkMode
        ? const <String>{}
        : (ref.watch(stickerPackIdsProvider(widget.stickerKeys.first)).value ??
              const <String>{});
    final hasLoadedInitial =
        widget.isBulkMode ||
        ref.watch(stickerPackIdsProvider(widget.stickerKeys.first)).hasValue;
    final selectedIds = _selectedPackIds ?? initialIds;

    return Padding(
      padding: EdgeInsets.only(
        left: 20,
        right: 20,
        bottom: MediaQuery.viewInsetsOf(context).bottom + 20,
      ),
      child: Column(
        mainAxisSize: .min,
        crossAxisAlignment: .stretch,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  widget.isBulkMode
                      ? 'Add ${widget.stickerKeys.length} stickers to packs'
                      : 'Packs',
                  style: textTheme.titleMedium?.copyWith(fontWeight: .w600),
                ),
              ),
              TextButton.icon(
                onPressed: _isSaving
                    ? null
                    : () => _createPackInline().ignore(),
                icon: const Icon(Icons.add_rounded, size: 18),
                label: const Text('New pack'),
              ),
            ],
          ),
          if (_errorMessage != null)
            Padding(
              padding: const .only(bottom: 8),
              child: Text(
                _errorMessage!,
                style: TextStyle(color: colorScheme.error),
              ),
            ),
          Flexible(
            child: switch (packsAsync) {
              AsyncLoading() => const Padding(
                padding: .symmetric(vertical: 32),
                child: Center(child: CircularProgressIndicator()),
              ),
              AsyncError(:final error) => Padding(
                padding: const .symmetric(vertical: 24),
                child: Text('Failed to load packs: $error'),
              ),
              AsyncData(:final value) when value.isEmpty => Padding(
                padding: const .symmetric(vertical: 28),
                child: Center(
                  child: Text(
                    'No packs yet. Tap "New pack" to create one.',
                    style: textTheme.bodyMedium?.copyWith(
                      color: colorScheme.onSurfaceVariant,
                    ),
                  ),
                ),
              ),
              AsyncData(:final value) => ListView.builder(
                shrinkWrap: true,
                itemCount: value.length,
                itemBuilder: (_, index) {
                  final pack = value[index];
                  final isChecked = selectedIds.contains(pack.id);
                  return CheckboxListTile(
                    contentPadding: .zero,
                    value: isChecked,
                    title: Text(pack.name),
                    subtitle: Text(
                      '${pack.stickerCount} '
                      '${pack.stickerCount == 1 ? 'sticker' : 'stickers'}',
                    ),
                    onChanged: (!hasLoadedInitial || _isSaving)
                        ? null
                        : (checked) {
                            setState(() {
                              final next = {...selectedIds};
                              if (checked ?? false) {
                                next.add(pack.id);
                              } else {
                                next.remove(pack.id);
                              }
                              _selectedPackIds = next;
                            });
                          },
                  );
                },
              ),
            },
          ),
          const SizedBox(height: 12),
          FilledButton(
            onPressed:
                (!hasLoadedInitial ||
                    _isSaving ||
                    (widget.isBulkMode && selectedIds.isEmpty))
                ? null
                : () => _save(selectedIds).ignore(),
            style: FilledButton.styleFrom(
              minimumSize: const Size.fromHeight(48),
              shape: const StadiumBorder(),
            ),
            child: _isSaving
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : Text(widget.isBulkMode ? 'Add to selected packs' : 'Save'),
          ),
        ],
      ),
    );
  }
}
