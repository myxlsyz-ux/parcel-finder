import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:image_picker/image_picker.dart';
import 'package:prism_ui/icons/glyph.dart';
import 'package:prism_ui/icons/glyph_icon.dart';
import 'package:prism_ui/icons/glyphs.dart';
import 'package:prism_ui/prism_ui.dart';

import '../code_parser.dart';
import '../locator_controller.dart';
import '../models.dart';
import 'about_page.dart';
import 'app_glyphs.dart';
import 'app_scaffold.dart';
import 'result_viewer.dart';
import 'settings_sheet.dart';

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  final controller = LocatorController();
  final codeController = TextEditingController();
  final imagePicker = ImagePicker();

  @override
  void initState() {
    super.initState();
    controller.initialize();
  }

  @override
  void dispose() {
    codeController.dispose();
    controller.dispose();
    super.dispose();
  }

  void _onCodeChanged(String value) {
    final formatted = formatPickupCodeInput(value);
    if (formatted != value) {
      codeController.value = TextEditingValue(
        text: formatted,
        selection: TextSelection.collapsed(offset: formatted.length),
      );
    }
    controller.setCode(formatted);
  }

  void _insertDash() {
    final next = formatPickupCodeInput('${controller.code}-');
    codeController.value = TextEditingValue(
      text: next,
      selection: TextSelection.collapsed(offset: next.length),
    );
    controller.setCode(next);
  }

  Future<void> _pickImage(ImageSource source) async {
    try {
      final file = await imagePicker.pickImage(
        source: source,
        imageQuality: 92,
        maxWidth: 4096,
        maxHeight: 4096,
      );
      if (file == null) return;
      final bytes = await file.readAsBytes();
      if (!mounted) return;
      controller.setPhoto(file.path, bytes);
    } catch (e) {
      if (!mounted) return;
      showSheet(
        context: context,
        props: const SheetProps(detents: [0.3, 0.9]),
        builder: (_) => _MessageSheet(message: '读取图片失败：$e'),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colorScheme;
    return PrismPage(
      title: Text(
        '找件助手',
        style: AppTextStyle.pageTitle.of(context, emphasized: true),
      ),
      // 不放自绘返回按钮，返回交给系统返回手势与 prism_ui 的 drag-back。
      actions: [
        IconButton(
          tooltip: '云端设置',
          onPressed: () => showSheet(
            context: context,
            props: const SheetProps(detents: [0.42, 0.9]),
            builder: (_) => SettingsSheet(controller: controller),
          ),
          icon: GlyphIcon(AppGlyphs.sliders),
        ),
        IconButton(
          tooltip: '关于',
          onPressed: () => BaseNavigator.push(context, const AboutPage()),
          icon: GlyphIcon(AppGlyphs.person),
        ),
      ],
      body: ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final state = controller.state;
          return SingleChildScrollView(
            // 顶部让位由 PrismPage 统一处理（contentTopPadding）
            padding: EdgeInsets.only(
              left: 20,
              right: 20,
              bottom: MediaQuery.viewInsetsOf(context).bottom + 28,
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                // 引擎状态
                Align(
                  alignment: Alignment.centerLeft,
                  child: TonalChip(
                    label: controller.engineLabel,
                    color: colors.secondaryContainer,
                    foregroundColor: colors.onSecondaryContainer,
                  ),
                ),
                const SizedBox(height: 16),

                // 取件码输入
                Card(
                  child: Padding(
                    padding: const EdgeInsets.fromLTRB(16, 14, 16, 14),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          '取件码',
                          style: AppTextStyle.headline.of(context, emphasized: true),
                        ),
                        const SizedBox(height: 10),
                        TextField(
                          controller: codeController,
                          onChanged: _onCodeChanged,
                          keyboardType: TextInputType.number,
                          textInputAction: TextInputAction.done,
                          style: AppTextStyle.title1.of(context, emphasized: true),
                          decoration: InputDecoration(
                            hintText: '如 01-2-1234',
                            border: AppShape.input,
                            contentPadding: const EdgeInsets.symmetric(
                              horizontal: 14,
                              vertical: 12,
                            ),
                          ),
                        ),
                        const SizedBox(height: 10),
                        // 不抢焦点的按压面：点按插入横杠时数字键盘保持弹出
                        PressSurface(
                          fill: colors.secondaryContainer,
                          shape: AppShape.md,
                          onPressed: _insertDash,
                          padding: const EdgeInsets.symmetric(
                            horizontal: 16,
                            vertical: 10,
                          ),
                          child: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              GlyphIcon(
                                AppGlyphs.minus,
                                size: 18,
                                color: colors.onSecondaryContainer,
                              ),
                              const SizedBox(width: 8),
                              Text(
                                '输入横杠 -',
                                style: AppTextStyle.subheadline
                                    .of(context, emphasized: true)
                                    .copyWith(color: colors.onSecondaryContainer),
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(height: 10),
                        Text(
                          '货架 1~2 位 - 层 1 位 - 序号 4 位；只输 1 位货架时自动补 0',
                          style: AppTextStyle.footnote
                              .of(context)
                              .copyWith(color: colors.onSurfaceVariant),
                        ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 16),

                // 照片区域
                _PhotoCard(
                  bytes: controller.photoBytes,
                  onTapImage: () => _pickImage(ImageSource.gallery),
                ),
                const SizedBox(height: 12),

                // 两个入口：拍照 / 上传图片
                Row(
                  children: [
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: () => _pickImage(ImageSource.camera),
                        icon: GlyphIcon(
                          AppGlyphs.camera,
                          color: colors.onPrimary,
                          size: 20,
                        ),
                        label: const Text('拍照'),
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: OutlinedButton.icon(
                        onPressed: () => _pickImage(ImageSource.gallery),
                        icon: GlyphIcon(
                          AppGlyphs.photo,
                          color: colors.primary,
                          size: 20,
                        ),
                        label: const Text('上传图片'),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 20),

                // 结果区
                switch (state) {
                  UiAnalyzing() => const _AnalyzingCard(),
                  UiSuccess(:final result) => _ResultCard(
                      result: result,
                      onZoom: () {
                        final bytes = result.annotatedBytes;
                        if (bytes != null) {
                          BaseNavigator.push(
                            context,
                            ResultViewerPage(bytes: bytes),
                          );
                        }
                      },
                    ),
                  UiError(:final message) => _ErrorCard(message: message),
                  UiIdle() => _IdleHint(ready: controller.codeComplete),
                },
              ],
            ),
          );
        },
      ),
    );
  }
}

class _PhotoCard extends StatelessWidget {
  const _PhotoCard({required this.bytes, required this.onTapImage});

  final Uint8List? bytes;
  final VoidCallback onTapImage;

  @override
  Widget build(BuildContext context) {
    final colors = context.colorScheme;
    return Card(
      onPressed: bytes != null ? onTapImage : null,
      child: SizedBox(
        height: 220,
        child: bytes == null
            ? NullStatus(
                label: '拍一张或选一张货架照片',
                description: '取件码输完并选好照片后会自动开始识别',
                illustration: const _PackageIllustration(),
              )
            : ClipPath(
                clipper: _RoundedClipper(AppCorner.lg.toDouble()),
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    Image.memory(bytes!, fit: BoxFit.cover),
                    Positioned(
                      right: 12,
                      bottom: 12,
                      child: TonalChip(
                        label: '点击更换',
                        color: colors.inverseSurface.withValues(alpha: 0.78),
                        foregroundColor: colors.onInverseSurface,
                      ),
                    ),
                  ],
                ),
              ),
      ),
    );
  }
}

class _RoundedClipper extends CustomClipper<Path> {
  const _RoundedClipper(this.radius);
  final double radius;

  @override
  Path getClip(Size size) {
    return Path()
      ..addRRect(RRect.fromRectAndRadius(
        Offset.zero & size,
        Radius.circular(radius),
      ));
  }

  @override
  bool shouldReclip(_RoundedClipper old) => old.radius != radius;
}

class _PackageIllustration implements Illustration {
  const _PackageIllustration();

  @override
  Glyph get glyph => AppGlyphs.package;

  @override
  bool get isError => false;
}

class _AnalyzingCard extends StatelessWidget {
  const _AnalyzingCard();

  @override
  Widget build(BuildContext context) => Card(
        child: Padding(
          padding: const EdgeInsets.symmetric(vertical: 28, horizontal: 16),
          child: Column(
            children: [
              const ActivityIndicator(),
              const SizedBox(height: 14),
              Text(
                '正在识别取件码位置…',
                style: AppTextStyle.headline.of(context, emphasized: true),
              ),
            ],
          ),
        ),
      );
}

class _ResultCard extends StatelessWidget {
  const _ResultCard({required this.result, required this.onZoom});

  final LocateResult result;
  final VoidCallback onZoom;

  @override
  Widget build(BuildContext context) {
    final colors = context.colorScheme;
    if (!result.found) {
      return NullStatus(
        label: '没找到包裹',
        description: result.message,
        illustration: const _PackageIllustration(),
      );
    }
    final annotated = result.annotatedBytes;
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                GlyphBadge(glyph: Glyphs.pin, tone: GlyphTone.data),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        result.positionText == null
                            ? '找到了！'
                            : '包裹在图片中的${result.positionText}',
                        style: AppTextStyle.title2.of(context, emphasized: true),
                      ),
                      Text(
                        result.location,
                        style: AppTextStyle.subheadline
                            .of(context)
                            .copyWith(color: colors.onSurfaceVariant),
                      ),
                    ],
                  ),
                ),
              ],
            ),
            if (annotated != null) ...[
              const SizedBox(height: 12),
              Card(
                onPressed: onZoom,
                child: Stack(
                  fit: StackFit.expand,
                  children: [
                    Image.memory(annotated, fit: BoxFit.fitWidth),
                    Positioned(
                      right: 10,
                      bottom: 10,
                      child: TonalChip(
                        label: '点击放大',
                        color: colors.inverseSurface.withValues(alpha: 0.78),
                        foregroundColor: colors.onInverseSurface,
                      ),
                    ),
                  ],
                ),
              ),
            ],
            const SizedBox(height: 10),
            Text(
              '识别文本：${result.matchedText ?? '-'}  ·  置信度 ${(result.confidence * 100).toInt()}%  ·  ${result.elapsedMs}ms  ·  ${result.engineName}',
              style: AppTextStyle.footnote
                  .of(context)
                  .copyWith(color: colors.onSurfaceVariant),
            ),
          ],
        ),
      ),
    );
  }
}

class _ErrorCard extends StatelessWidget {
  const _ErrorCard({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) => NullStatus(
        label: '识别出错',
        description: message,
        illustration: const _ErrorIllustration(),
      );
}

class _ErrorIllustration implements Illustration {
  const _ErrorIllustration();

  @override
  Glyph get glyph => Glyphs.close;

  @override
  bool get isError => true;
}

class _IdleHint extends StatelessWidget {
  const _IdleHint({required this.ready});

  final bool ready;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 8),
        child: Text(
          ready
              ? '取件码已就绪，拍照或上传图片后自动定位包裹'
              : '输入取件码，再拍照或上传货架照片，系统会自动用红框标出包裹',
          style: AppTextStyle.footnote
              .of(context)
              .copyWith(color: context.colorScheme.onSurfaceVariant),
          textAlign: TextAlign.center,
        ),
      );
}

class _MessageSheet extends StatelessWidget {
  const _MessageSheet({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(message, style: AppTextStyle.body.of(context)),
            const SizedBox(height: 16),
            FilledButton(
              onPressed: () => context.safeNestedPop(),
              child: const Text('知道了'),
            ),
          ],
        ),
      );
}
