import 'package:material_ui/material_ui.dart';
import 'package:yolker/core/app_destination.dart';

/// Shared pill-sized destination row used in both the floating navigation bar
/// and its upward destination menu.
class DestinationNavItem extends StatelessWidget {
  const new({
    required this.destination,
    required this.circleColor,
    required this.iconColor,
    required this.labelColor,
    required this.onTap,
    this.labelWeight = .w500,
    this.trailing,
    super.key,
  });

  static const double height = 75;
  static const double circleSize = 60;

  final AppDestination destination;
  final Color circleColor;
  final Color iconColor;
  final Color labelColor;
  final FontWeight labelWeight;
  final Widget? trailing;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;

    return InkWell(
      customBorder: const StadiumBorder(),
      onTap: onTap,
      child: SizedBox(
        height: height,
        child: Padding(
          padding: const .symmetric(horizontal: 8),
          child: Row(
            children: [
              DecoratedBox(
                decoration: BoxDecoration(color: circleColor, shape: .circle),
                child: SizedBox(
                  height: circleSize,
                  width: circleSize,
                  child: Icon(destination.icon, size: 20, color: iconColor),
                ),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Text(
                  destination.label,
                  maxLines: 1,
                  overflow: .ellipsis,
                  style: textTheme.titleMedium?.copyWith(
                    fontWeight: labelWeight,
                    color: labelColor,
                  ),
                ),
              ),
              if (trailing case final trailingWidget?)
                Padding(padding: const .only(right: 10), child: trailingWidget),
            ],
          ),
        ),
      ),
    );
  }
}
