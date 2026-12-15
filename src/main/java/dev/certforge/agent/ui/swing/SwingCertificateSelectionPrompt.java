
package dev.certforge.agent.ui.swing;

import dev.certforge.agent.prompt.CertificateSelectionPrompt;
import dev.certforge.agent.token.TokenCertificate;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.List;
import java.util.Optional;

public class SwingCertificateSelectionPrompt
        implements CertificateSelectionPrompt {

    private static final int DIALOG_WIDTH = 720;
    private static final int EMPTY_DIALOG_WIDTH = 560;

    private static final int MAX_VISIBLE_CERTIFICATES = 4;
    private static final int HORIZONTAL_PADDING = 32;

    @Override
    public Optional<TokenCertificate> select(
            List<TokenCertificate> certificates
    ) {
        return SwingUi.call(() -> showSelectionDialog(certificates));
    }

    private Optional<TokenCertificate> showSelectionDialog(
            List<TokenCertificate> certificates
    ) {
        boolean hasCertificates =
                certificates != null && !certificates.isEmpty();

        List<TokenCertificate> availableCertificates =
                hasCertificates ? certificates : List.of();

        JDialog dialog = new JDialog(
                (Frame) null,
                "CertForge - Digital Identity",
                true
        );

        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);

        // Header
        JLabel title = new JLabel(
                hasCertificates
                        ? "Choose your digital identity"
                        : "No signing identity available"
        );

        title.setFont(FontManager.semiBold(21f));

        JLabel description = new JLabel(
                hasCertificates
                        ? "Select the identity you want to use to sign this document."
                        : "Connect a security token containing a signing certificate to continue."
        );

        description.setFont(FontManager.regular(14f));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        header.add(title);
        header.add(Box.createVerticalStrut(12));
        header.add(description);

        // Main content
        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.setOpaque(false);

        // Keep a direct reference to the list.
        JList<TokenCertificate> list = hasCertificates
                ? new JList<>(
                availableCertificates.toArray(TokenCertificate[]::new)
        )
                : null;

        if (hasCertificates) {
            CertificateRenderer renderer = new CertificateRenderer();

            list.setCellRenderer(renderer);
            list.setFixedCellHeight(-1);
            list.setFixedCellWidth(-1);
            list.setLayoutOrientation(JList.VERTICAL);
            list.setSelectionMode(
                    ListSelectionModel.SINGLE_SELECTION
            );
            list.setSelectedIndex(0);

            // Transparent list background.
            list.setOpaque(false);

            int visibleCount = Math.min(
                    availableCertificates.size(),
                    MAX_VISIBLE_CERTIFICATES
            );

            list.setVisibleRowCount(visibleCount);

            JScrollPane scrollPane = new JScrollPane(list);
            scrollPane.setBorder(BorderFactory.createEmptyBorder());
            scrollPane.setOpaque(false);
            scrollPane.getViewport().setOpaque(false);

            scrollPane.setHorizontalScrollBarPolicy(
                    ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
            );

            // Measure the visible certificate cards.
            int listHeight = calculateListHeight(
                    list,
                    renderer,
                    availableCertificates,
                    visibleCount
            );

            scrollPane.setPreferredSize(new Dimension(
                    DIALOG_WIDTH - HORIZONTAL_PADDING * 2,
                    listHeight
            ));

            center.add(scrollPane, BorderLayout.CENTER);
            center.add(
                    createSecurityInformation(),
                    BorderLayout.SOUTH
            );

        } else {
            center.add(
                    createEmptyState(),
                    BorderLayout.CENTER
            );
        }

        // Actions
        JButton cancel = new JButton("Cancel");
        cancel.setFont(FontManager.medium(13f));
        cancel.setPreferredSize(new Dimension(105, 38));

        JButton continueButton = new JButton("Continue");
        continueButton.setFont(FontManager.semiBold(13f));
        continueButton.setPreferredSize(new Dimension(125, 38));

        continueButton.putClientProperty(
                "JButton.buttonType",
                "default"
        );

        continueButton.setEnabled(hasCertificates);

        TokenCertificate[] selected = {null};

        continueButton.addActionListener(e -> {
            if (list == null) {
                return;
            }

            TokenCertificate certificate = list.getSelectedValue();

            if (certificate == null) {
                return;
            }

            try {
                certificate.certificate().checkValidity();
            } catch (Exception exception) {
                JOptionPane.showMessageDialog(
                        dialog,
                        "This certificate is not currently valid. "
                                + "Please choose another identity.",
                        "Identity unavailable",
                        JOptionPane.WARNING_MESSAGE
                );
                return;
            }

            selected[0] = certificate;
            dialog.dispose();
        });

        cancel.addActionListener(e -> dialog.dispose());

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 10, 0)
        );

        actions.setOpaque(false);
        actions.add(cancel);
        actions.add(continueButton);

        // Main layout
        JPanel root = new JPanel(
                new BorderLayout(0, hasCertificates ? 24 : 18)
        );

        root.setBorder(new EmptyBorder(
                hasCertificates ? 30 : 24,
                28,
                hasCertificates ? 26 : 20,
                28
        ));

        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);

        // Default action
        dialog.getRootPane().setDefaultButton(
                hasCertificates ? continueButton : cancel
        );

        dialog.pack();

        // Keep normal selection dialog dimensions.
        if (hasCertificates) {
            dialog.setSize(
                    DIALOG_WIDTH,
                    dialog.getHeight()
            );
        } else {
            dialog.setSize(
                    EMPTY_DIALOG_WIDTH,
                    dialog.getHeight()
            );
        }

        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);

        return Optional.ofNullable(selected[0]);
    }


    private JPanel createEmptyState() {
        JLabel title = new JLabel(
                "No signing certificates found"
        );
        title.setFont(FontManager.semiBold(14f));

        JLabel description = new JLabel(
                "<html><div style='text-align:center;width:340px;'>"
                        + "Connect your security token and make sure "
                        + "it contains a valid signing certificate."
                        + "<br><br>"
                        + "You can close this window and try again "
                        + "after connecting your token."
                        + "</div></html>"
        );
        description.setFont(FontManager.regular(12f));

        Color secondary = UIManager.getColor(
                "Label.disabledForeground"
        );

        if (secondary != null) {
            description.setForeground(secondary);
        }

        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        description.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(
                content,
                BoxLayout.Y_AXIS
        ));

        content.add(title);
        content.add(Box.createVerticalStrut(10));
        content.add(description);

        // Card
        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(cardSurface());
        card.setOpaque(true);

        Color borderColor = UIManager.getColor(
                "Component.borderColor"
        );

        if (borderColor == null) {
            borderColor = UIManager.getColor(
                    "Separator.foreground"
            );
        }

        card.setBorder(BorderFactory.createCompoundBorder(
                new FlatRoundedBorder(
                        borderColor,
                        12
                ),
                new EmptyBorder(22, 20, 22, 20)
        ));

        card.add(content);

        // Center the card without imposing a fixed height.
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);
        wrapper.add(card);

        return wrapper;
    }

    private static Color cardSurface() {
        Color base = UIManager.getColor("Panel.background");

        if (base == null) {
            base = new Color(60, 63, 65);
        }

        return new Color(
                Math.min(255, base.getRed() + 12),
                Math.min(255, base.getGreen() + 12),
                Math.min(255, base.getBlue() + 12)
        );
    }


    private JLabel createSecurityInformation() {
        JLabel information = new JLabel(
                "Your private signing key stays on your security token."
        );

        information.setFont(FontManager.regular(12f));
        information.setIcon(
                UIManager.getIcon("OptionPane.informationIcon")
        );
        information.setIconTextGap(10);

        Color secondary = UIManager.getColor(
                "Label.disabledForeground"
        );

        if (secondary != null) {
            information.setForeground(secondary);
        }

        return information;
    }

    private int calculateListHeight(
            JList<TokenCertificate> list,
            CertificateRenderer renderer,
            List<TokenCertificate> certificates,
            int visibleCount
    ) {
        int height = 0;

        for (int i = 0; i < visibleCount; i++) {
            Component component =
                    renderer.getListCellRendererComponent(
                            list,
                            certificates.get(i),
                            i,
                            false,
                            false
                    );

            height += component.getPreferredSize().height;
        }

        return height;
    }
}
