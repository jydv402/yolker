import 'package:material_ui/material_ui.dart';

import 'package:yolker/theme/motion_tokens.dart';

/// Immediate same-frame press scale; falls back to instant state under
/// reduced motion.
class PressableScale extends StatefulWidget {
  const new({
    required this.onTap,
    required this.child,
    super.key,
    this.onLongPress,
    this.isEnabled = true,
  });

  final VoidCallback? onTap;
  final VoidCallback? onLongPress;
  final Widget child;
  final bool isEnabled;

  @override
  State<PressableScale> createState() => _PressableScaleState();
}

class _PressableScaleState extends State<PressableScale> {
  bool _isPressed = false;

  void _setPressed(bool value) {
    if (_isPressed == value) return;
    setState(() => _isPressed = value);
  }

  @override
  Widget build(BuildContext context) {
    final duration = MotionTokens.resolve(context, MotionTokens.shortest);
    return GestureDetector(
      behavior: .opaque,
      onTapDown: widget.isEnabled ? (_) => _setPressed(true) : null,
      onTapUp: widget.isEnabled ? (_) => _setPressed(false) : null,
      onTapCancel: widget.isEnabled ? () => _setPressed(false) : null,
      onTap: widget.isEnabled ? widget.onTap : null,
      onLongPress: widget.isEnabled ? widget.onLongPress : null,
      child: AnimatedScale(
        scale: _isPressed ? 0.96 : 1,
        duration: duration,
        curve: MotionTokens.standard,
        child: widget.child,
      ),
    );
  }
}

/// Bounded horizontal shake (±6 px, 2 oscillations) for rejection feedback.
/// Under reduced motion, renders [child] statically with no shake.
class RejectShake extends StatefulWidget {
  const new({required this.triggerCount, required this.child, super.key});

  final int triggerCount;
  final Widget child;

  @override
  State<RejectShake> createState() => _RejectShakeState();
}

class _RejectShakeState extends State<RejectShake>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: MotionTokens.reject,
  );

  late final Animation<double> _offsetX = TweenSequence<double>(
    [
      TweenSequenceItem(tween: Tween(begin: 0, end: -6), weight: 1),
      TweenSequenceItem(tween: Tween(begin: -6, end: 6), weight: 2),
      TweenSequenceItem(tween: Tween(begin: 6, end: -4), weight: 2),
      TweenSequenceItem(tween: Tween(begin: -4, end: 0), weight: 1),
    ],
  ).animate(CurvedAnimation(parent: _controller, curve: MotionTokens.standard));

  @override
  void didUpdateWidget(covariant RejectShake oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.triggerCount > oldWidget.triggerCount) {
      if (MediaQuery.disableAnimationsOf(context)) {
        _controller.value = 0;
      } else {
        _controller.forward(from: 0).ignore();
      }
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AnimatedBuilder(
    animation: _offsetX,
    child: widget.child,
    builder: (_, child) =>
        Transform.translate(offset: Offset(_offsetX.value, 0), child: child),
  );
}

/// M3 Expressive icon-only button that morphs from a circular pill to a
/// rounded square on press, honoring reduced motion.
class ExpressiveMorphIconButton extends StatefulWidget {
  const new({
    required this.icon,
    required this.tooltip,
    required this.backgroundColor,
    required this.foregroundColor,
    required this.onTap,
    super.key,
    this.isBusy = false,
    this.isEnabled = true,
  });

  final IconData icon;
  final String tooltip;
  final Color backgroundColor;
  final Color foregroundColor;
  final VoidCallback? onTap;
  final bool isBusy;
  final bool isEnabled;

  @override
  State<ExpressiveMorphIconButton> createState() =>
      _ExpressiveMorphIconButtonState();
}

class _ExpressiveMorphIconButtonState extends State<ExpressiveMorphIconButton> {
  bool _isPressed = false;

  void _setPressed(bool value) {
    if (_isPressed == value) return;
    setState(() => _isPressed = value);
  }

  @override
  Widget build(BuildContext context) {
    final active = widget.isEnabled && !widget.isBusy && widget.onTap != null;
    final duration = MotionTokens.resolve(context, MotionTokens.shortest);
    final radius = _isPressed ? 12.0 : 28.0;
    final bg = active
        ? widget.backgroundColor
        : widget.backgroundColor.withValues(alpha: 0.45);

    return Semantics(
      button: true,
      enabled: active,
      label: widget.tooltip,
      child: Tooltip(
        message: widget.tooltip,
        child: GestureDetector(
          behavior: .opaque,
          onTapDown: active ? (_) => _setPressed(true) : null,
          onTapUp: active ? (_) => _setPressed(false) : null,
          onTapCancel: active ? () => _setPressed(false) : null,
          onTap: active ? widget.onTap : null,
          child: AnimatedContainer(
            duration: duration,
            curve: MotionTokens.standard,
            height: 52,
            width: .infinity,
            transform: .diagonal3Values(
              _isPressed ? 0.985 : 1,
              _isPressed ? 0.96 : 1,
              1,
            ),
            transformAlignment: .center,
            decoration: BoxDecoration(
              color: bg,
              borderRadius: .all(.circular(radius)),
            ),
            child: Center(
              child: widget.isBusy
                  ? SizedBox(
                      height: 20,
                      width: 20,
                      child: CircularProgressIndicator(
                        strokeWidth: 2.2,
                        color: widget.foregroundColor,
                      ),
                    )
                  : Icon(widget.icon, color: widget.foregroundColor, size: 24),
            ),
          ),
        ),
      ),
    );
  }
}
