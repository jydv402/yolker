import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/app_failure.dart';
import 'package:yolker/data/repositories/sticker_library_repository.dart';

/// Modal dialog for creating or renaming a sticker pack with inline error
/// reporting (e.g. duplicate name).
class PackNameDialog extends StatefulWidget {
  const new({
    required this.title,
    required this.confirmLabel,
    required this.onSubmit,
    this.initialName = '',
    super.key,
  });

  final String title;
  final String confirmLabel;
  final String initialName;
  final Future<AppFailure?> Function(String name) onSubmit;

  static Future<bool> show(
    BuildContext context, {
    required String title,
    required String confirmLabel,
    required Future<AppFailure?> Function(String name) onSubmit,
    String initialName = '',
  }) async {
    final result = await showDialog<bool>(
      context: context,
      builder: (_) => PackNameDialog(
        title: title,
        confirmLabel: confirmLabel,
        initialName: initialName,
        onSubmit: onSubmit,
      ),
    );
    return result ?? false;
  }

  @override
  State<PackNameDialog> createState() => _PackNameDialogState();
}

class _PackNameDialogState extends State<PackNameDialog> {
  late final TextEditingController _controller = TextEditingController(
    text: widget.initialName,
  );
  late final FocusNode _focusNode = FocusNode();
  String? _errorText;
  bool _isSaving = false;

  @override
  void dispose() {
    _controller.dispose();
    _focusNode.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (_isSaving) return;
    final trimmed = _controller.text.trim();
    if (trimmed.isEmpty) {
      setState(() => _errorText = 'Enter a pack name.');
      return;
    }
    if (trimmed.length > maxPackNameLength) {
      setState(() => _errorText = 'Max $maxPackNameLength characters.');
      return;
    }
    setState(() {
      _isSaving = true;
      _errorText = null;
    });
    final navigator = Navigator.of(context);
    final failure = await widget.onSubmit(trimmed);
    if (!mounted) return;
    if (failure != null) {
      setState(() {
        _isSaving = false;
        _errorText = failure.userMessage;
      });
      return;
    }
    navigator.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: Text(widget.title),
      content: TextField(
        controller: _controller,
        focusNode: _focusNode,
        autofocus: true,
        maxLength: maxPackNameLength,
        textCapitalization: .sentences,
        textInputAction: .done,
        enabled: !_isSaving,
        decoration: InputDecoration(
          hintText: 'Pack name',
          errorText: _errorText,
        ),
        onSubmitted: (_) => _submit().ignore(),
      ),
      actions: [
        TextButton(
          onPressed: _isSaving ? null : () => Navigator.of(context).pop(false),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: _isSaving ? null : () => _submit().ignore(),
          child: _isSaving
              ? const SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(strokeWidth: 2),
                )
              : Text(widget.confirmLabel),
        ),
      ],
    );
  }
}
