/**
 * Self-contained validation demos. Each class shows one scenario and one way to present
 * messages, and has its own {@code main} method. The examples can be read from top to
 * bottom and run individually without shared demo helpers.
 *
 * <p><b>Concepts used in the examples</b></p>
 * <ul>
 *   <li>A <b>validator</b> ({@code RXValidator}) groups checks, usually for one form.
 *       Its {@code statusProperty()} combines their states and can be bound to a button.
 *       Call {@code validate()} to check the whole form on submission.</li>
 *   <li>A <b>check</b> ({@code RXCheck} or {@code RXValueCheck}) is created with
 *       {@code validator.check(...)}. It specifies which inputs to observe and which rules
 *       to apply. Changing an input reruns the rules.</li>
 *   <li>A <b>rule</b> such as {@code errorIf(predicate, "message")} reports an error when
 *       its predicate is true. {@code warnIf(predicate, "message")} reports a warning.
 *       Errors block submission. Warnings allow the user to continue. For a message with
 *       a code or text derived from the input, use {@code rule(value -> ...)} and return
 *       {@code RXValidationMessage.error(...)} or {@code RXValidationMessage.warning(...)}.
 *       Return {@code null} if there is no problem. To report several messages from one
 *       rule, for example one per invalid attachment, use {@code reportingRule((value, report) -> {...})}
 *       and call {@code report.error(...)} for each problem.</li>
 *   <li><b>Revealing</b> a check makes its messages visible. Rules can evaluate while
 *       their messages are hidden, so an untouched form does not show errors. By default,
 *       a field reveals problems after a one-second pause in typing. Leaving the field
 *       or calling {@code validate()} also reveals checks. {@code reset()} hides them again.</li>
 *   <li><b>Feedback</b> ({@code RXValidationFeedback}) connects checks to fields with
 *       {@code show(check, field)} and presents their results. It can mark fields with
 *       red or yellow borders, show a hint card that follows focus, display icons or
 *       labels, or pass the messages to an application renderer.</li>
 *   <li><b>RXOverlayPane</b> draws hint cards and icons over its content. Placing the
 *       form inside it also supplies the error border styles for standard JavaFX controls.</li>
 *   <li><b>Disposal</b> releases the validator's and feedback's listeners on inputs and
 *       fields. Call {@code dispose()} on both when the form is no longer needed.</li>
 * </ul>
 *
 * <p><b>Ways to display messages</b></p>
 * <ul>
 *   <li>{@link MarksOnlyLoginDemo} uses red borders alone.</li>
 *   <li>{@link HintCardChangePasswordDemo} uses a hint card alone.</li>
 *   <li>{@link IconsNetworkSettingsDemo} uses icons with messages in their tooltips.</li>
 *   <li>{@link LabelsShippingAddressDemo} places a label below each field.</li>
 *   <li>{@link RendererErrorSummaryDemo} draws a custom error summary.</li>
 *   <li>{@link MaterialContactDemo} places labels below Material text fields.</li>
 * </ul>
 *
 * <p><b>Rules and form workflows</b></p>
 * <ul>
 *   <li>{@link AsyncUsernameIconsDemo} checks availability as the user types, showing
 *       a spinner while waiting and a check mark for an available name.</li>
 *   <li>{@link AsyncOnSubmitCouponDemo} contacts the server on submission and sets a timeout.</li>
 *   <li>{@link ServerRejectProfileDemo} handles a value rejected by the server during a save.</li>
 *   <li>{@link ConditionalCancelReasonDemo} enables a check only when its condition holds.</li>
 *   <li>{@link CrossFieldStayDatesDemo} checks the relationship between two fields.</li>
 *   <li>{@link GroupsSettingsTabsDemo} includes each tab's validator in a dialog-wide validator.</li>
 *   <li>{@link RevealOnLeaveReviewDemo} defers feedback while the user is typing.</li>
 *   <li>{@link ResetGuestListDemo} clears and resets the form after each entry.</li>
 *   <li>{@link ReportingRuleAttachmentsDemo} reports multiple problems in an attachment
 *       list from a single rule.</li>
 * </ul>
 *
 * <p>Start with {@link MarksOnlyLoginDemo}, the shortest example. Then see
 * {@link HintCardChangePasswordDemo} and {@link LabelsShippingAddressDemo} for two common
 * ways to display messages. The remaining examples can be read in any order.</p>
 */
package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;
