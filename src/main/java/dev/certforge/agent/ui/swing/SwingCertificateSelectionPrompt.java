
package dev.certforge.agent.ui.swing;

import dev.certforge.agent.prompt.CertificateSelectionPrompt;
import dev.certforge.agent.token.TokenCertificate;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Optional;

public class SwingCertificateSelectionPrompt
        implements CertificateSelectionPrompt {

    private static final int DIALOG_WIDTH = 720;
    private static final int CARD_HEIGHT = 144;
    private static final int MAX_VISIBLE_CERTIFICATES = 4;

    @Override
    public Optional<TokenCertificate> select(
            List<TokenCertificate> certificates
    ) {
        return SwingUi.call(() -> showSelectionDialog(certificates));
    }

    private Optional<TokenCertificate> showSelectionDialog(
            List<TokenCertificate> certificates
    ) {
        if (certificates == null || certificates.isEmpty()) {
            return Optional.empty();
        }

        JDialog dialog = new JDialog(
                (Frame) null,
                "CertForge - Digital Identity",
                true
        );

        dialog.setDefaultCloseOperation(
                WindowConstants.DISPOSE_ON_CLOSE
        );

        dialog.setResizable(false);

        // Header
        JLabel title = new JLabel("Choose your digital identity");
        title.setFont(FontManager.semiBold(21f));

        JLabel description = new JLabel(
                "Select the identity you want to use to sign this document."
        );
        description.setFont(FontManager.regular(14f));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        header.add(title);
        header.add(Box.createVerticalStrut(12));
        header.add(description);

        // Certificate list
        JList<TokenCertificate> list = new JList<>(
                certificates.toArray(TokenCertificate[]::new)
        );

        list.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        list.setCellRenderer(new CertificateRenderer());
        list.setFixedCellHeight(CARD_HEIGHT);
        list.setSelectedIndex(0);

        int visibleCount = Math.min(
                certificates.size(),
                MAX_VISIBLE_CERTIFICATES
        );

        JScrollPane scrollPane = new JScrollPane(list);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setHorizontalScrollBarPolicy(
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );

        scrollPane.setPreferredSize(new Dimension(
                DIALOG_WIDTH - 64,
                visibleCount * CARD_HEIGHT
        ));

        // Security information
        JLabel information = new JLabel(
                "Your private signing key stays on your security token."
        );

        information.setFont(FontManager.regular(12f));
        information.setIcon(UIManager.getIcon("OptionPane.informationIcon"));
        information.setIconTextGap(10);
        information.setForeground(
                UIManager.getColor("Label.disabledForeground")
        );

        // Actions
        JButton cancel = new JButton("Cancel");
        cancel.setFont(FontManager.medium(13f));
        cancel.setPreferredSize(new Dimension(105, 38));

        JButton continueButton = new JButton("Continue");
        continueButton.setFont(FontManager.semiBold(13f));
        continueButton.setPreferredSize(new Dimension(125, 38));

        continueButton.putClientProperty(
                "JButton.buttonType", "default"
        );

        TokenCertificate[] selected = {null};

        continueButton.addActionListener(e -> {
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

        actions.add(cancel);
        actions.add(continueButton);

        // Main layout
        JPanel center = new JPanel(new BorderLayout(0, 18));
        center.add(scrollPane, BorderLayout.CENTER);
        center.add(information, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout(0, 28));
        root.setBorder(new EmptyBorder(32, 32, 28, 32));

        root.add(header, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(continueButton);

        dialog.setMinimumSize(new Dimension(
                DIALOG_WIDTH,
                440
        ));

        dialog.pack();
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);

        return Optional.ofNullable(selected[0]);
    }
}
