import 'package:material_ui/material_ui.dart';

enum AppDestination {
  stickers('Stickers', Icons.sticky_note_2_rounded),
  packs('Packs', Icons.collections_bookmark_rounded),
  statuses('Statuses', Icons.amp_stories_rounded),
  voiceNotes('Voice Notes', Icons.mic_rounded),
  videoNotes('Video Notes', Icons.videocam_rounded);

  new(this.label, this.icon);

  final String label;
  final IconData icon;
}
