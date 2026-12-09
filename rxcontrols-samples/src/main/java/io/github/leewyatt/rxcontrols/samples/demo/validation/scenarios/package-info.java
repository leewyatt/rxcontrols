/**
 * 一组小的校验 Demo：每个只演示一个场景、一种显示消息的方式，代码从上到下写完，
 * 不依赖共用的辅助类，每个类都有自己的 {@code main} 方法，可以直接运行。
 *
 * <p><b>先认识几个概念</b>（每个 Demo 的注释里都会用到）：</p>
 * <ul>
 *   <li><b>校验器</b> {@code RXValidator}：一组检查，通常一张表单一个。
 *       它的状态 {@code statusProperty()} 汇总所有检查项，可以绑定到按钮上；
 *       {@code validate()} 在提交时检查整张表单。</li>
 *   <li><b>检查项</b> {@code RXCheck} / {@code RXValueCheck}：由 {@code validator.check(...)} 创建，
 *       说明"检查哪些输入、用哪些规则"。输入一变，规则自动重新运行。</li>
 *   <li><b>规则</b>：{@code errorIf(条件, "文字")} 在条件为 true（值有问题）时报错，
 *       {@code warnIf(条件, "文字")} 在条件为 true 时报警告。错误阻止提交，警告只提醒、不阻止。
 *       消息要带编号（code）或文字随值变化时，用 {@code rule(值 -> 消息或 null)} 自己返回消息
 *       （{@code RXValidationMessage.error(...)} / {@code warning(...)}），返回 null 表示没有问题。
 *       一条规则要报多条消息（例如附件列表里每个有问题的文件各一条）时，用
 *       {@code reportingRule((值, report) -> {...})}，每发现一个问题调用一次 {@code report.error(...)}。</li>
 *   <li><b>揭示</b>（reveal）：检查项一直在算，但它的消息要等"揭示"后才显示给用户，
 *       免得用户还没开始填就看到一片红。三种情况会揭示：用户在字段里停止输入一秒而这时有问题、
 *       焦点离开字段、调用 {@code validate()}；{@code reset()} 重新隐藏。</li>
 *   <li><b>反馈</b> {@code RXValidationFeedback}：检查项不认识界面，反馈负责把它们挂到字段上
 *       （{@code show(检查项, 字段)}），并决定怎么显示：红框/黄框标记、跟随焦点的提示卡、
 *       字段上的图标、字段下方的 Label，或交给应用自己画。</li>
 *   <li><b>RXOverlayPane</b>：提示卡和图标画在它上面，所以页面要放在它里面；
 *       JavaFX 原生控件的红框样式也要在它里面才有。</li>
 *   <li><b>释放</b>：校验器和反馈都在监听输入和字段，表单不用了要调用 {@code dispose()}。</li>
 * </ul>
 *
 * <p><b>显示消息的几种方式：</b></p>
 * <ul>
 *   <li>{@link MarksOnlyLoginDemo}：
 *       只有红框，没有文字；</li>
 *   <li>{@link HintCardChangePasswordDemo}：
 *       只用提示卡；</li>
 *   <li>{@link IconsNetworkSettingsDemo}：
 *       只用图标，消息在图标的 tooltip 里；</li>
 *   <li>{@link LabelsShippingAddressDemo}：
 *       每个字段下方一个 Label；</li>
 *   <li>{@link RendererErrorSummaryDemo}：
 *       用渲染函数自己画一个错误汇总；</li>
 *   <li>{@link MaterialContactDemo}：
 *       Material 风格的输入框，每个下方一个 Label。</li>
 * </ul>
 *
 * <p><b>规则和流程：</b></p>
 * <ul>
 *   <li>{@link AsyncUsernameIconsDemo}：
 *       边输入边查服务器，等待时转圈，通过时打勾；</li>
 *   <li>{@link AsyncOnSubmitCouponDemo}：
 *       只在提交时查服务器，带超时；</li>
 *   <li>{@link ServerRejectProfileDemo}：
 *       保存时服务器拒绝某个值；</li>
 *   <li>{@link ConditionalCancelReasonDemo}：
 *       满足条件时才检查的字段；</li>
 *   <li>{@link CrossFieldStayDatesDemo}：
 *       一个检查项同时看两个字段；</li>
 *   <li>{@link GroupsSettingsTabsDemo}：
 *       每个标签页一个校验器，再合成整个对话框的校验器；</li>
 *   <li>{@link RevealOnLeaveReviewDemo}：
 *       只在离开字段时显示消息；</li>
 *   <li>{@link ResetGuestListDemo}：
 *       每录入一条就清空表单并重置；</li>
 *   <li>{@link ReportingRuleAttachmentsDemo}：
 *       一条规则报告多条消息，附件列表里每个有问题的文件各一条。</li>
 * </ul>
 *
 * <p>建议阅读顺序：先看 {@link MarksOnlyLoginDemo}（最少的代码），再看
 * {@link HintCardChangePasswordDemo} 和 {@link LabelsShippingAddressDemo}（最常用的两种显示方式），
 * 然后按需要看其他场景。</p>
 */
package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;
