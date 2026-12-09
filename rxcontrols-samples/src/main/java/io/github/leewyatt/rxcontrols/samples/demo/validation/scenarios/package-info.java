/**
 * Small validation demos, each one scenario with one way of showing the
 * messages, written out in full without shared helpers so that each reads
 * from top to bottom. Every class has a {@code main} method.
 *
 * <p>Ways of showing the messages:</p>
 * <ul>
 *   <li>{@link MarksOnlyLoginDemo}:
 *       marks only, no text;</li>
 *   <li>{@link HintCardChangePasswordDemo}:
 *       the hint card only;</li>
 *   <li>{@link IconsNetworkSettingsDemo}:
 *       icons with tooltips only;</li>
 *   <li>{@link LabelsShippingAddressDemo}:
 *       a label under each field;</li>
 *   <li>{@link RendererErrorSummaryDemo}:
 *       a renderer that builds an error summary;</li>
 *   <li>{@link MaterialContactDemo}:
 *       Material fields with a label under each.</li>
 * </ul>
 *
 * <p>Rules and flows:</p>
 * <ul>
 *   <li>{@link AsyncUsernameIconsDemo}:
 *       a server check while typing, with the waiting icon and the check mark;</li>
 *   <li>{@link AsyncOnSubmitCouponDemo}:
 *       a server check only on submit, with a timeout;</li>
 *   <li>{@link ServerRejectProfileDemo}:
 *       the server refuses a value on save;</li>
 *   <li>{@link ConditionalCancelReasonDemo}:
 *       a field checked only under a condition;</li>
 *   <li>{@link CrossFieldStayDatesDemo}:
 *       one check over two fields;</li>
 *   <li>{@link GroupsSettingsTabsDemo}:
 *       one group per tab, included in a group for the dialog;</li>
 *   <li>{@link RevealOnLeaveReviewDemo}:
 *       messages only when leaving a field;</li>
 *   <li>{@link ResetGuestListDemo}:
 *       a form cleared and reset after each entry.</li>
 * </ul>
 */
package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;
