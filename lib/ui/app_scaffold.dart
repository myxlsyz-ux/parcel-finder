import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';

/// 统一的 prism_ui 页面骨架：浮动 AppBar + LoadingBar，返回交给系统手势与 drag-back。
class PrismPage extends StatefulWidget {
  const PrismPage({
    super.key,
    required this.title,
    this.actions = const [],
    this.loading = false,
    required this.body,
  });

  final Widget title;
  final List<Widget> actions;
  final bool loading;
  final Widget body;

  @override
  State<PrismPage> createState() => _PrismPageState();
}

class _PrismPageState extends State<PrismPage> {
  final _loading = ValueNotifier<bool>(false);

  @override
  void initState() {
    super.initState();
    _loading.value = widget.loading;
  }

  @override
  void didUpdateWidget(PrismPage old) {
    super.didUpdateWidget(old);
    if (_loading.value != widget.loading) _loading.value = widget.loading;
  }

  @override
  void dispose() {
    _loading.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    // prism_ui 的浮动 AppBar 叠在 body 之上；body 的 MediaQuery top padding
    // 会被显式 padding 覆盖，因此统一在这里让出「状态栏 + 工具栏 + 间隙」。
    final top = context.contentTopPadding;
    return PrismScaffold(
      bar: ScaffoldBar(
        isCompact: false,
        listenable: Listenable.merge(const []),
        loading: _loading,
        builder: (_) => AppBar(
          title: widget.title,
          actions: widget.actions,
        ),
      ),
      body: Padding(
        padding: EdgeInsets.only(top: top),
        child: widget.body,
      ),
    );
  }
}
