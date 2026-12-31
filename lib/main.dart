import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';

import 'l10n.dart';
import 'ui/home_page.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const ParcelFinderApp());
}

class ParcelFinderApp extends StatelessWidget {
  const ParcelFinderApp({super.key});

  static const seedColor = Color(0xFF007AFF);

  ThemeData _theme(Brightness brightness) => ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: seedColor,
          brightness: brightness,
          style: ColorStyle.vivid,
        ),
      );

  @override
  Widget build(BuildContext context) => PrismApp(
        title: '找件助手',
        debugShowCheckedModeBanner: false,
        theme: _theme(Brightness.light),
        darkTheme: _theme(Brightness.dark),
        themeMode: ThemeMode.system,
        localizationsDelegates: appLocalizationsDelegates,
        supportedLocales: const [Locale('zh', 'CN')],
        locale: const Locale('zh', 'CN'),
        liquidGlass: LiquidGlassQuality.standard,
        builder: (context, child) {
          final size = MediaQuery.sizeOf(context);
          return ViewScope(
            size: size,
            isMobile: size.width < 600,
            child: child!,
          );
        },
        home: const HomePage(),
      );
}
