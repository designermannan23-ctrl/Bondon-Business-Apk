import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onDocumentCreated, onDocumentWritten } from "firebase-functions/v2/firestore";
import * as admin from "firebase-admin";

admin.initializeApp();
const db = admin.firestore();
const FieldValue = admin.firestore.FieldValue;

const SUPER_ADMIN_UID = "Z8JcZDWuS3T4gwPmtCL1ugFpL1p2";

type UserRole =
  | "super_admin"
  | "admin"
  | "committee"
  | "accountant"
  | "business_manager"
  | "collector"
  | "member";

interface CallerContext {
  uid: string;
  name: string;
  role: UserRole;
  organizationId: string;
}

async function requireRole(
  auth: { uid: string } | undefined,
  allowedRoles: UserRole[]
): Promise<CallerContext> {
  if (!auth?.uid) {
    throw new HttpsError("unauthenticated", "লগইন করা প্রয়োজন।");
  }
  const userSnap = await db.collection("users").doc(auth.uid).get();
  const data = userSnap.data();

  if (auth.uid === SUPER_ADMIN_UID) {
    return {
      uid: auth.uid,
      name: (data?.displayName as string) || "সুপার অ্যাডমিন",
      role: "super_admin",
      organizationId: (data?.organizationId as string) || "bondhon_main",
    };
  }

  if (!userSnap.exists || data?.active !== true) {
    throw new HttpsError("permission-denied", "ব্যবহারকারী সক্রিয় নয় বা অনুমতি নেই।");
  }

  const role = (data.role as UserRole) || "member";
  if (!allowedRoles.includes(role)) {
    throw new HttpsError("permission-denied", "এই কাজের জন্য আপনার প্রয়োজনীয় অনুমতি নেই।");
  }

  return {
    uid: auth.uid,
    name: (data.displayName as string) || (data.email as string) || auth.uid,
    role,
    organizationId: (data.organizationId as string) || "bondhon_main",
  };
}

async function writeAuditLog(
  tx: admin.firestore.Transaction | null,
  params: {
    organizationId: string;
    actorUid: string;
    actorName: string;
    actorRole: string;
    action: string;
    targetCollection: string;
    targetId: string;
    details: string;
  }
) {
  const ref = db.collection("audit_logs").doc();
  const payload = {
    ...params,
    createdAt: FieldValue.serverTimestamp(),
  };
  if (tx) {
    tx.set(ref, payload);
  } else {
    await ref.set(payload);
  }
}

function assertPositiveInt(value: unknown, fieldName: string): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value <= 0) {
    throw new HttpsError("invalid-argument", `${fieldName} অবশ্যই ধনাত্মক পূর্ণসংখ্যা (পয়সা) হতে হবে।`);
  }
  return value;
}

/**
 * 1. Approve PENDING Transaction (Maker-Checker enforced)
 */
export const approveTransaction = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin", "admin", "accountant"]);
  const txId = request.data?.txId as string;
  if (!txId || typeof txId !== "string") {
    throw new HttpsError("invalid-argument", "লেনদেনের আইডি আবশ্যক।");
  }

  await db.runTransaction(async (t) => {
    const txRef = db.collection("transactions").doc(txId);
    const txSnap = await t.get(txRef);
    if (!txSnap.exists) {
      throw new HttpsError("not-found", "লেনদেনটি খুঁজে পাওয়া যায়নি।");
    }
    const txData = txSnap.data()!;
    if (txData.status !== "PENDING") {
      throw new HttpsError("failed-precondition", "শুধুমাত্র অপেক্ষমাণ (PENDING) লেনদেন অনুমোদন করা যায়।");
    }
    if (txData.submitterId === caller.uid) {
      throw new HttpsError(
        "permission-denied",
        "মেকার-চেকার নীতি অনুযায়ী নিজের দাখিলকৃত লেনদেন নিজে অনুমোদন করা যায় না।"
      );
    }

    const amountPoisha = assertPositiveInt(txData.amountPoisha, "amountPoisha");
    const txType = txData.txType as string;
    const debitAccountId = (txData.debitAccountId as string) || "";
    const creditAccountId = (txData.creditAccountId as string) || "";
    const businessId = (txData.businessId as string) || "";
    const memberId = (txData.memberId as string) || "";

    const debitAccRef = debitAccountId ? db.collection("accounts").doc(debitAccountId) : null;
    const creditAccRef = creditAccountId ? db.collection("accounts").doc(creditAccountId) : null;
    const bizRef = businessId ? db.collection("businesses").doc(businessId) : null;
    const memberRef = memberId ? db.collection("members").doc(memberId) : null;

    const debitAccSnap = debitAccRef ? await t.get(debitAccRef) : null;
    const creditAccSnap = creditAccRef ? await t.get(creditAccRef) : null;
    const bizSnap = bizRef ? await t.get(bizRef) : null;
    const memberSnap = memberRef ? await t.get(memberRef) : null;

    const journalLines: Array<{
      accountId: string;
      accountName: string;
      accountType: string;
      debitPoisha: number;
      creditPoisha: number;
    }> = [];

    if (txType === "INCOME") {
      if (!debitAccRef || !debitAccSnap?.exists) {
        throw new HttpsError("failed-precondition", "আয়ের জমার হিসাব পাওয়া যায়নি।");
      }
      t.update(debitAccRef, {
        balancePoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      if (bizRef && bizSnap?.exists) {
        t.update(bizRef, {
          totalIncomePoisha: FieldValue.increment(amountPoisha),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      journalLines.push(
        {
          accountId: debitAccountId,
          accountName: (debitAccSnap.data()?.name as string) || "নগদ/ব্যাংক",
          accountType: (debitAccSnap.data()?.accountType as string) || "ASSET",
          debitPoisha: amountPoisha,
          creditPoisha: 0,
        },
        {
          accountId: `INCOME_${businessId || "ORG"}`,
          accountName: (txData.category as string) || "ব্যবসায়িক আয়",
          accountType: "INCOME",
          debitPoisha: 0,
          creditPoisha: amountPoisha,
        }
      );
    } else if (txType === "EXPENSE") {
      if (!creditAccRef || !creditAccSnap?.exists) {
        throw new HttpsError("failed-precondition", "ব্যয়ের উৎসের হিসাব পাওয়া যায়নি।");
      }
      const currentBal = (creditAccSnap.data()?.balancePoisha as number) || 0;
      if (currentBal < amountPoisha) {
        throw new HttpsError("failed-precondition", "নির্বাচিত হিসাবে পর্যাপ্ত ব্যালেন্স নেই।");
      }
      t.update(creditAccRef, {
        balancePoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      if (bizRef && bizSnap?.exists) {
        t.update(bizRef, {
          totalExpensePoisha: FieldValue.increment(amountPoisha),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      journalLines.push(
        {
          accountId: `EXPENSE_${businessId || "ORG"}`,
          accountName: (txData.category as string) || "ব্যবসায়িক ব্যয়",
          accountType: "EXPENSE",
          debitPoisha: amountPoisha,
          creditPoisha: 0,
        },
        {
          accountId: creditAccountId,
          accountName: (creditAccSnap.data()?.name as string) || "নগদ/ব্যাংক",
          accountType: (creditAccSnap.data()?.accountType as string) || "ASSET",
          debitPoisha: 0,
          creditPoisha: amountPoisha,
        }
      );
    } else if (txType === "TRANSFER") {
      if (!debitAccRef || !debitAccSnap?.exists || !creditAccRef || !creditAccSnap?.exists) {
        throw new HttpsError("failed-precondition", "উৎস ও গন্তব্য হিসাব উভয়ই আবশ্যক।");
      }
      if (debitAccountId === creditAccountId) {
        throw new HttpsError("invalid-argument", "একই হিসাবে ট্রান্সফার করা যায় না।");
      }
      const sourceBal = (creditAccSnap.data()?.balancePoisha as number) || 0;
      if (sourceBal < amountPoisha) {
        throw new HttpsError("failed-precondition", "উৎস হিসাবে পর্যাপ্ত ব্যালেন্স নেই।");
      }
      t.update(creditAccRef, {
        balancePoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      t.update(debitAccRef, {
        balancePoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      journalLines.push(
        {
          accountId: debitAccountId,
          accountName: (debitAccSnap.data()?.name as string) || "গন্তব্য হিসাব",
          accountType: "ASSET",
          debitPoisha: amountPoisha,
          creditPoisha: 0,
        },
        {
          accountId: creditAccountId,
          accountName: (creditAccSnap.data()?.name as string) || "উৎস হিসাব",
          accountType: "ASSET",
          debitPoisha: 0,
          creditPoisha: amountPoisha,
        }
      );
    } else if (txType === "INVESTMENT") {
      if (!debitAccRef || !debitAccSnap?.exists || !memberRef || !memberSnap?.exists) {
        throw new HttpsError("failed-precondition", "সদস্য এবং জমার হিসাব আবশ্যক।");
      }
      t.update(debitAccRef, {
        balancePoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      t.update(memberRef, {
        totalCapitalPoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      journalLines.push(
        {
          accountId: debitAccountId,
          accountName: (debitAccSnap.data()?.name as string) || "নগদ/ব্যাংক",
          accountType: "ASSET",
          debitPoisha: amountPoisha,
          creditPoisha: 0,
        },
        {
          accountId: `EQUITY_${memberId}`,
          accountName: `সদস্য মূলধন (${memberSnap.data()?.fullName || memberId})`,
          accountType: "EQUITY",
          debitPoisha: 0,
          creditPoisha: amountPoisha,
        }
      );
    } else if (txType === "WITHDRAWAL") {
      if (!creditAccRef || !creditAccSnap?.exists || !memberRef || !memberSnap?.exists) {
        throw new HttpsError("failed-precondition", "সদস্য এবং উৎসের হিসাব আবশ্যক।");
      }
      const accBal = (creditAccSnap.data()?.balancePoisha as number) || 0;
      const memberCap = (memberSnap.data()?.totalCapitalPoisha as number) || 0;
      if (accBal < amountPoisha || memberCap < amountPoisha) {
        throw new HttpsError("failed-precondition", "উত্তোলনের জন্য পর্যাপ্ত মূলধন বা ব্যালেন্স নেই।");
      }
      t.update(creditAccRef, {
        balancePoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      t.update(memberRef, {
        totalCapitalPoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      journalLines.push(
        {
          accountId: `EQUITY_${memberId}`,
          accountName: `মূলধন উত্তোলন (${memberSnap.data()?.fullName || memberId})`,
          accountType: "EQUITY",
          debitPoisha: amountPoisha,
          creditPoisha: 0,
        },
        {
          accountId: creditAccountId,
          accountName: (creditAccSnap.data()?.name as string) || "নগদ/ব্যাংক",
          accountType: "ASSET",
          debitPoisha: 0,
          creditPoisha: amountPoisha,
        }
      );
    } else {
      throw new HttpsError("failed-precondition", `অসমর্থিত লেনদেনের ধরন: ${txType}`);
    }

    const totalDebit = journalLines.reduce((acc, l) => acc + l.debitPoisha, 0);
    const totalCredit = journalLines.reduce((acc, l) => acc + l.creditPoisha, 0);
    if (totalDebit !== totalCredit || totalDebit !== amountPoisha) {
      throw new HttpsError("internal", "দ্বি-তরফা দাখিলায় ডেবিট এবং ক্রেডিট সমান নয়।");
    }

    const journalRef = db.collection("journal_entries").doc();
    t.set(journalRef, {
      organizationId: txData.organizationId || caller.organizationId,
      businessId: businessId,
      transactionId: txId,
      voucherNumber: txData.voucherNumber || txId.slice(0, 8).toUpperCase(),
      description: txData.description || txData.category || txType,
      entryType: "STANDARD",
      reversedEntryId: "",
      lines: journalLines,
      totalDebitPoisha: totalDebit,
      totalCreditPoisha: totalCredit,
      createdBy: txData.submitterId,
      approvedBy: caller.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    t.update(txRef, {
      status: "POSTED",
      approverId: caller.uid,
      approverName: caller.name,
      postedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(t, {
      organizationId: txData.organizationId || caller.organizationId,
      actorUid: caller.uid,
      actorName: caller.name,
      actorRole: caller.role,
      action: "APPROVE_TRANSACTION",
      targetCollection: "transactions",
      targetId: txId,
      details: `${txType} (${amountPoisha} পয়সা) অনুমোদন ও পোস্টিং সম্পন্ন`,
    });
  });

  return { ok: true };
});

/**
 * 2. Reject PENDING Transaction
 */
export const rejectTransaction = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin", "admin", "accountant"]);
  const txId = request.data?.txId as string;
  const reason = ((request.data?.reason as string) || "তথ্য সঠিক নয়").slice(0, 300);

  await db.runTransaction(async (t) => {
    const txRef = db.collection("transactions").doc(txId);
    const txSnap = await t.get(txRef);
    if (!txSnap.exists) throw new HttpsError("not-found", "লেনদেনটি পাওয়া যায়নি।");
    const txData = txSnap.data()!;
    if (txData.status !== "PENDING") {
      throw new HttpsError("failed-precondition", "শুধুমাত্র অপেক্ষমাণ লেনদেন বাতিল করা যায়।");
    }

    t.update(txRef, {
      status: "REJECTED",
      approverId: caller.uid,
      approverName: caller.name,
      rejectionReason: reason,
      updatedAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(t, {
      organizationId: txData.organizationId || caller.organizationId,
      actorUid: caller.uid,
      actorName: caller.name,
      actorRole: caller.role,
      action: "REJECT_TRANSACTION",
      targetCollection: "transactions",
      targetId: txId,
      details: `বাতিলের কারণ: ${reason}`,
    });
  });

  return { ok: true };
});

/**
 * 3. Reverse POSTED Transaction via immutable REVERSAL entry
 */
export const reverseTransaction = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin", "admin", "accountant"]);
  const txId = request.data?.txId as string;
  const reason = ((request.data?.reason as string) || "হিসাব সংশোধনী রিভার্সাল").slice(0, 300);

  await db.runTransaction(async (t) => {
    const txRef = db.collection("transactions").doc(txId);
    const txSnap = await t.get(txRef);
    if (!txSnap.exists) throw new HttpsError("not-found", "লেনদেনটি পাওয়া যায়নি।");
    const txData = txSnap.data()!;
    if (txData.status !== "POSTED") {
      throw new HttpsError("failed-precondition", "শুধুমাত্র পোস্টেড লেনদেন রিভার্স করা যায়।");
    }

    const journalQuery = await t.get(
      db.collection("journal_entries").where("transactionId", "==", txId).limit(1)
    );
    if (journalQuery.empty) {
      throw new HttpsError("not-found", "মূল জার্নাল এন্ট্রি পাওয়া যায়নি।");
    }
    const origJournalDoc = journalQuery.docs[0];
    const origJournal = origJournalDoc.data();

    const amountPoisha = assertPositiveInt(txData.amountPoisha, "amountPoisha");
    const txType = txData.txType as string;
    const debitAccountId = (txData.debitAccountId as string) || "";
    const creditAccountId = (txData.creditAccountId as string) || "";
    const businessId = (txData.businessId as string) || "";
    const memberId = (txData.memberId as string) || "";

    if (txType === "INCOME" && debitAccountId) {
      t.update(db.collection("accounts").doc(debitAccountId), {
        balancePoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      if (businessId) {
        t.update(db.collection("businesses").doc(businessId), {
          totalIncomePoisha: FieldValue.increment(-amountPoisha),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    } else if (txType === "EXPENSE" && creditAccountId) {
      t.update(db.collection("accounts").doc(creditAccountId), {
        balancePoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      if (businessId) {
        t.update(db.collection("businesses").doc(businessId), {
          totalExpensePoisha: FieldValue.increment(-amountPoisha),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    } else if (txType === "TRANSFER" && debitAccountId && creditAccountId) {
      t.update(db.collection("accounts").doc(debitAccountId), {
        balancePoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      t.update(db.collection("accounts").doc(creditAccountId), {
        balancePoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else if (txType === "INVESTMENT" && debitAccountId && memberId) {
      t.update(db.collection("accounts").doc(debitAccountId), {
        balancePoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      t.update(db.collection("members").doc(memberId), {
        totalCapitalPoisha: FieldValue.increment(-amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else if (txType === "WITHDRAWAL" && creditAccountId && memberId) {
      t.update(db.collection("accounts").doc(creditAccountId), {
        balancePoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
      t.update(db.collection("members").doc(memberId), {
        totalCapitalPoisha: FieldValue.increment(amountPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    const reversedLines = (origJournal.lines as Array<Record<string, unknown>>).map((line) => ({
      accountId: line.accountId,
      accountName: line.accountName,
      accountType: line.accountType,
      debitPoisha: line.creditPoisha,
      creditPoisha: line.debitPoisha,
    }));

    const reversalTxRef = db.collection("transactions").doc();
    t.set(reversalTxRef, {
      organizationId: txData.organizationId || caller.organizationId,
      businessId,
      txType: "REVERSAL",
      category: `রিভার্সাল: ${txData.category || txType}`,
      voucherNumber: `REV-${txData.voucherNumber || txId.slice(0, 6)}`,
      description: reason,
      amountPoisha,
      debitAccountId: creditAccountId,
      creditAccountId: debitAccountId,
      memberId,
      memberName: txData.memberName || "",
      reversedTxId: txId,
      status: "POSTED",
      submitterId: caller.uid,
      submitterName: caller.name,
      approverId: caller.uid,
      approverName: caller.name,
      idempotencyKey: `REV_${txId}`,
      createdAt: FieldValue.serverTimestamp(),
      postedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const reversalJournalRef = db.collection("journal_entries").doc();
    t.set(reversalJournalRef, {
      organizationId: txData.organizationId || caller.organizationId,
      businessId,
      transactionId: reversalTxRef.id,
      voucherNumber: `REV-${origJournal.voucherNumber || ""}`,
      description: `রিভার্সাল (${origJournal.description || ""}): ${reason}`,
      entryType: "REVERSAL",
      reversedEntryId: origJournalDoc.id,
      lines: reversedLines,
      totalDebitPoisha: origJournal.totalCreditPoisha,
      totalCreditPoisha: origJournal.totalDebitPoisha,
      createdBy: caller.uid,
      approvedBy: caller.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    t.update(txRef, {
      status: "REVERSED",
      updatedAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(t, {
      organizationId: txData.organizationId || caller.organizationId,
      actorUid: caller.uid,
      actorName: caller.name,
      actorRole: caller.role,
      action: "REVERSE_TRANSACTION",
      targetCollection: "transactions",
      targetId: txId,
      details: `নতুন রিভার্সাল এন্ট্রি ${reversalTxRef.id} তৈরি হয়েছে। কারণ: ${reason}`,
    });
  });

  return { ok: true };
});

/**
 * 4. Approve & Disburse Loan with Automated Installment Schedule
 */
export const approveAndDisburseLoan = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin", "admin", "committee"]);
  const loanId = request.data?.loanId as string;
  const accountId = request.data?.accountId as string;
  if (!loanId || !accountId) {
    throw new HttpsError("invalid-argument", "ঋণের আইডি এবং হিসাব আইডি আবশ্যক।");
  }

  await db.runTransaction(async (t) => {
    const loanRef = db.collection("loans").doc(loanId);
    const accRef = db.collection("accounts").doc(accountId);
    const [loanSnap, accSnap] = await Promise.all([t.get(loanRef), t.get(accRef)]);

    if (!loanSnap.exists) throw new HttpsError("not-found", "ঋণের আবেদন পাওয়া যায়নি।");
    if (!accSnap.exists) throw new HttpsError("not-found", "বিতরণের হিসাব পাওয়া যায়নি।");

    const loan = loanSnap.data()!;
    if (loan.status !== "PENDING") {
      throw new HttpsError("failed-precondition", "শুধুমাত্র অপেক্ষমাণ ঋণ বিতরণ করা যায়।");
    }
    if (loan.submitterId === caller.uid) {
      throw new HttpsError("permission-denied", "নিজের আবেদনকৃত ঋণ নিজে অনুমোদন করা যায় না।");
    }

    const principalPoisha = assertPositiveInt(loan.principalPoisha, "principalPoisha");
    const accBal = (accSnap.data()?.balancePoisha as number) || 0;
    if (accBal < principalPoisha) {
      throw new HttpsError("failed-precondition", "ঋণ বিতরণের জন্য হিসাবে পর্যাপ্ত ব্যালেন্স নেই।");
    }

    const interestRateBps = (loan.interestRateBps as number) || 0;
    const totalInterestPoisha = Math.round((principalPoisha * interestRateBps) / 10000);
    const totalPayablePoisha = principalPoisha + totalInterestPoisha;
    const count = Math.max(1, (loan.installmentCount as number) || 1);
    const baseInstallment = Math.floor(totalPayablePoisha / count);
    const remainder = totalPayablePoisha - baseInstallment * count;

    const now = new Date();
    const schedule = Array.from({ length: count }, (_, idx) => {
      const due = new Date(now.getFullYear(), now.getMonth() + idx + 1, now.getDate());
      const amount = idx === count - 1 ? baseInstallment + remainder : baseInstallment;
      return {
        installmentNo: idx + 1,
        dueDate: due.toISOString().slice(0, 10),
        totalPoisha: amount,
        paidPoisha: 0,
        status: "PENDING",
      };
    });

    t.update(accRef, {
      balancePoisha: FieldValue.increment(-principalPoisha),
      updatedAt: FieldValue.serverTimestamp(),
    });

    t.update(loanRef, {
      disbursementAccountId: accountId,
      totalPayablePoisha,
      paidPoisha: 0,
      remainingPoisha: totalPayablePoisha,
      installmentAmountPoisha: baseInstallment,
      schedule,
      status: "DISBURSED",
      approverId: caller.uid,
      disbursedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const txRef = db.collection("transactions").doc();
    t.set(txRef, {
      organizationId: loan.organizationId || caller.organizationId,
      businessId: "",
      txType: "LOAN_DISBURSEMENT",
      category: "ঋণ বিতরণ",
      voucherNumber: `LN-${loanId.slice(0, 6).toUpperCase()}`,
      description: `সদস্য ${loan.memberName} কে ঋণ বিতরণ`,
      amountPoisha: principalPoisha,
      debitAccountId: `LOAN_RECEIVABLE_${loanId}`,
      creditAccountId: accountId,
      memberId: loan.memberId,
      memberName: loan.memberName,
      loanId,
      status: "POSTED",
      submitterId: loan.submitterId,
      approverId: caller.uid,
      approverName: caller.name,
      idempotencyKey: `LOAN_DISB_${loanId}`,
      createdAt: FieldValue.serverTimestamp(),
      postedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const journalRef = db.collection("journal_entries").doc();
    t.set(journalRef, {
      organizationId: loan.organizationId || caller.organizationId,
      businessId: "",
      transactionId: txRef.id,
      voucherNumber: `LN-${loanId.slice(0, 6).toUpperCase()}`,
      description: `ঋণ বিতরণ - ${loan.memberName} (আয় নয়)`,
      entryType: "STANDARD",
      reversedEntryId: "",
      lines: [
        {
          accountId: `LOAN_RECEIVABLE_${loan.memberId}`,
          accountName: `সদস্য ঋণ প্রাপ্য (${loan.memberName})`,
          accountType: "ASSET",
          debitPoisha: principalPoisha,
          creditPoisha: 0,
        },
        {
          accountId: accountId,
          accountName: (accSnap.data()?.name as string) || "নগদ/ব্যাংক",
          accountType: "ASSET",
          debitPoisha: 0,
          creditPoisha: principalPoisha,
        },
      ],
      totalDebitPoisha: principalPoisha,
      totalCreditPoisha: principalPoisha,
      createdBy: loan.submitterId,
      approvedBy: caller.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(t, {
      organizationId: loan.organizationId || caller.organizationId,
      actorUid: caller.uid,
      actorName: caller.name,
      actorRole: caller.role,
      action: "DISBURSE_LOAN",
      targetCollection: "loans",
      targetId: loanId,
      details: `${loan.memberName} এর অনুকূলে ${principalPoisha} পয়সা ঋণ বিতরণ`,
    });
  });

  return { ok: true };
});

/**
 * 5. Collect Loan Installment (Principal repayment is NOT Income)
 */
export const collectLoanInstallment = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin", "admin", "accountant", "collector"]);
  const loanId = request.data?.loanId as string;
  const accountId = request.data?.accountId as string;
  const amountPoisha = assertPositiveInt(request.data?.amountPoisha, "amountPoisha");

  await db.runTransaction(async (t) => {
    const loanRef = db.collection("loans").doc(loanId);
    const accRef = db.collection("accounts").doc(accountId);
    const [loanSnap, accSnap] = await Promise.all([t.get(loanRef), t.get(accRef)]);

    if (!loanSnap.exists) throw new HttpsError("not-found", "ঋণ খুঁজে পাওয়া যায়নি।");
    if (!accSnap.exists) throw new HttpsError("not-found", "জমার হিসাব পাওয়া যায়নি।");

    const loan = loanSnap.data()!;
    if (loan.status !== "DISBURSED") {
      throw new HttpsError("failed-precondition", "শুধুমাত্র চলমান ঋণের কিস্তি আদায় করা যায়।");
    }

    const remaining = (loan.remainingPoisha as number) || 0;
    const appliedAmount = Math.min(amountPoisha, remaining);
    if (appliedAmount <= 0) {
      throw new HttpsError("failed-precondition", "এই ঋণের কোনো বকেয়া অবশিষ্ট নেই।");
    }

    let pool = appliedAmount;
    const schedule = ((loan.schedule as Array<Record<string, unknown>>) || []).map((item) => {
      if (pool <= 0 || item.status === "PAID") return item;
      const total = (item.totalPoisha as number) || 0;
      const paid = (item.paidPoisha as number) || 0;
      const dueHere = Math.max(0, total - paid);
      const payHere = Math.min(pool, dueHere);
      pool -= payHere;
      const newPaid = paid + payHere;
      return {
        ...item,
        paidPoisha: newPaid,
        status: newPaid >= total ? "PAID" : "PENDING",
      };
    });

    const newPaidTotal = ((loan.paidPoisha as number) || 0) + appliedAmount;
    const newRemaining = Math.max(0, remaining - appliedAmount);

    t.update(accRef, {
      balancePoisha: FieldValue.increment(appliedAmount),
      updatedAt: FieldValue.serverTimestamp(),
    });

    t.update(loanRef, {
      paidPoisha: newPaidTotal,
      remainingPoisha: newRemaining,
      schedule,
      status: newRemaining === 0 ? "COMPLETED" : "DISBURSED",
      updatedAt: FieldValue.serverTimestamp(),
    });

    const txRef = db.collection("transactions").doc();
    t.set(txRef, {
      organizationId: loan.organizationId || caller.organizationId,
      businessId: "",
      txType: "LOAN_REPAYMENT",
      category: "ঋণের কিস্তি আদায়",
      voucherNumber: `LNR-${Date.now().toString().slice(-6)}`,
      description: `${loan.memberName} এর ঋণের কিস্তি আদায়`,
      amountPoisha: appliedAmount,
      debitAccountId: accountId,
      creditAccountId: `LOAN_RECEIVABLE_${loan.memberId}`,
      memberId: loan.memberId,
      memberName: loan.memberName,
      loanId,
      status: "POSTED",
      submitterId: caller.uid,
      submitterName: caller.name,
      approverId: caller.uid,
      approverName: caller.name,
      idempotencyKey: `LNR_${loanId}_${Date.now()}`,
      createdAt: FieldValue.serverTimestamp(),
      postedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const journalRef = db.collection("journal_entries").doc();
    t.set(journalRef, {
      organizationId: loan.organizationId || caller.organizationId,
      businessId: "",
      transactionId: txRef.id,
      voucherNumber: `LNR-${txRef.id.slice(0, 6).toUpperCase()}`,
      description: `ঋণের কিস্তি আদায় - ${loan.memberName}`,
      entryType: "STANDARD",
      reversedEntryId: "",
      lines: [
        {
          accountId: accountId,
          accountName: (accSnap.data()?.name as string) || "নগদ/ব্যাংক",
          accountType: "ASSET",
          debitPoisha: appliedAmount,
          creditPoisha: 0,
        },
        {
          accountId: `LOAN_RECEIVABLE_${loan.memberId}`,
          accountName: `সদস্য ঋণ প্রাপ্য (${loan.memberName})`,
          accountType: "ASSET",
          debitPoisha: 0,
          creditPoisha: appliedAmount,
        },
      ],
      totalDebitPoisha: appliedAmount,
      totalCreditPoisha: appliedAmount,
      createdBy: caller.uid,
      approvedBy: caller.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(t, {
      organizationId: loan.organizationId || caller.organizationId,
      actorUid: caller.uid,
      actorName: caller.name,
      actorRole: caller.role,
      action: "COLLECT_LOAN_INSTALLMENT",
      targetCollection: "loans",
      targetId: loanId,
      details: `${loan.memberName} হতে ${appliedAmount} পয়সা কিস্তি আদায়`,
    });
  });

  return { ok: true };
});

/**
 * 6. Collect Monthly Due / Advance Deposit
 */
export const collectMonthlyDue = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin", "admin", "accountant", "collector"]);
  const memberId = request.data?.memberId as string;
  const monthKey = request.data?.monthKey as string;
  const accountId = request.data?.accountId as string;
  const amountPoisha = assertPositiveInt(request.data?.amountPoisha, "amountPoisha");
  const isAdvance = Boolean(request.data?.isAdvance);

  if (!memberId || !monthKey || !accountId) {
    throw new HttpsError("invalid-argument", "সদস্য, মাস এবং হিসাব নির্বাচন আবশ্যক।");
  }

  await db.runTransaction(async (t) => {
    const memberRef = db.collection("members").doc(memberId);
    const accRef = db.collection("accounts").doc(accountId);
    const orgRef = db.collection("organizations").doc(caller.organizationId);
    const dueId = `${memberId}_${monthKey}`;
    const dueRef = db.collection("dues").doc(dueId);

    const [memberSnap, accSnap, orgSnap, dueSnap] = await Promise.all([
      t.get(memberRef),
      t.get(accRef),
      t.get(orgRef),
      t.get(dueRef),
    ]);

    if (!memberSnap.exists) throw new HttpsError("not-found", "সদস্য পাওয়া যায়নি।");
    if (!accSnap.exists) throw new HttpsError("not-found", "হিসাব পাওয়া যায়নি।");

    const member = memberSnap.data()!;
    const monthlyFeePoisha = (orgSnap.data()?.monthlyDueAmountPoisha as number) || amountPoisha;

    t.update(accRef, {
      balancePoisha: FieldValue.increment(amountPoisha),
      updatedAt: FieldValue.serverTimestamp(),
    });

    t.update(memberRef, {
      totalCapitalPoisha: FieldValue.increment(amountPoisha),
      ...(isAdvance ? { advanceDepositPoisha: FieldValue.increment(amountPoisha) } : {}),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const prevPaid = dueSnap.exists ? ((dueSnap.data()?.paidAmountPoisha as number) || 0) : 0;
    const dueAmount = dueSnap.exists ? ((dueSnap.data()?.dueAmountPoisha as number) || monthlyFeePoisha) : monthlyFeePoisha;
    const newPaid = prevPaid + amountPoisha;
    const receiptNumber = `RCP-${Date.now().toString().slice(-6)}`;

    t.set(
      dueRef,
      {
        organizationId: caller.organizationId,
        memberId,
        memberUid: member.uid || "",
        memberName: member.fullName || "",
        monthKey,
        dueAmountPoisha: dueAmount,
        paidAmountPoisha: newPaid,
        status: newPaid >= dueAmount ? "PAID" : "PARTIAL",
        receiptNumber,
        collectedBy: caller.uid,
        createdAt: dueSnap.exists ? dueSnap.data()?.createdAt : FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    const txRef = db.collection("transactions").doc();
    t.set(txRef, {
      organizationId: caller.organizationId,
      businessId: "",
      txType: "MONTHLY_DUE",
      category: isAdvance ? "অগ্রিম চাঁদা জমা" : "মাসিক চাঁদা আদায়",
      voucherNumber: receiptNumber,
      description: `${member.fullName} (${monthKey}) চাঁদা জমা`,
      amountPoisha,
      debitAccountId: accountId,
      creditAccountId: `EQUITY_${memberId}`,
      memberId,
      memberName: member.fullName || "",
      dueMonth: monthKey,
      status: "POSTED",
      submitterId: caller.uid,
      submitterName: caller.name,
      approverId: caller.uid,
      approverName: caller.name,
      idempotencyKey: `DUE_${dueId}_${Date.now()}`,
      createdAt: FieldValue.serverTimestamp(),
      postedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    const journalRef = db.collection("journal_entries").doc();
    t.set(journalRef, {
      organizationId: caller.organizationId,
      businessId: "",
      transactionId: txRef.id,
      voucherNumber: receiptNumber,
      description: `মাসিক চাঁদা জমা - ${member.fullName} (${monthKey})`,
      entryType: "STANDARD",
      reversedEntryId: "",
      lines: [
        {
          accountId,
          accountName: (accSnap.data()?.name as string) || "নগদ/ব্যাংক",
          accountType: "ASSET",
          debitPoisha: amountPoisha,
          creditPoisha: 0,
        },
        {
          accountId: `EQUITY_${memberId}`,
          accountName: `সদস্য মূলধন/চাঁদা (${member.fullName})`,
          accountType: "EQUITY",
          debitPoisha: 0,
          creditPoisha: amountPoisha,
        },
      ],
      totalDebitPoisha: amountPoisha,
      totalCreditPoisha: amountPoisha,
      createdBy: caller.uid,
      approvedBy: caller.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(t, {
      organizationId: caller.organizationId,
      actorUid: caller.uid,
      actorName: caller.name,
      actorRole: caller.role,
      action: "COLLECT_MONTHLY_DUE",
      targetCollection: "dues",
      targetId: dueId,
      details: `${member.fullName} এর ${monthKey} মাসের চাঁদা ${amountPoisha} পয়সা আদায়`,
    });
  });

  return { ok: true };
});

/**
 * 7. Profit Distribution Engine (Percentages must equal 100%)
 */
export const executeProfitDistribution = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin", "admin"]);
  const periodLabel = (request.data?.periodLabel as string) || "";
  const totalProfitPoisha = assertPositiveInt(request.data?.totalProfitPoisha, "totalProfitPoisha");
  const memberSharePercent = request.data?.memberSharePercent as number;
  const reserveFundPercent = request.data?.reserveFundPercent as number;
  const reinvestmentPercent = request.data?.reinvestmentPercent as number;

  if (!periodLabel) {
    throw new HttpsError("invalid-argument", "মুনাফা বণ্টনের সময়কাল উল্লেখ করুন।");
  }
  if (
    !Number.isInteger(memberSharePercent) ||
    !Number.isInteger(reserveFundPercent) ||
    !Number.isInteger(reinvestmentPercent) ||
    memberSharePercent < 0 ||
    reserveFundPercent < 0 ||
    reinvestmentPercent < 0 ||
    memberSharePercent + reserveFundPercent + reinvestmentPercent !== 100
  ) {
    throw new HttpsError(
      "invalid-argument",
      "সদস্য শেয়ার, রিজার্ভ ফান্ড ও পুনঃবিনিয়োগের শতাংশের যোগফল অবশ্যই ১০০% হতে হবে।"
    );
  }

  const memberSharePoisha = Math.floor((totalProfitPoisha * memberSharePercent) / 100);
  const reserveFundPoisha = Math.floor((totalProfitPoisha * reserveFundPercent) / 100);
  const reinvestmentPoisha = totalProfitPoisha - memberSharePoisha - reserveFundPoisha;

  await db.runTransaction(async (t) => {
    const membersQuery = await t.get(
      db.collection("members")
        .where("organizationId", "==", caller.organizationId)
        .where("status", "==", "ACTIVE")
    );
    const activeMembers = membersQuery.docs.filter(
      (doc) => ((doc.data().totalCapitalPoisha as number) || 0) > 0
    );
    if (activeMembers.length === 0) {
      throw new HttpsError("failed-precondition", "মূলধনসহ কোনো সক্রিয় সদস্য পাওয়া যায়নি।");
    }

    const totalCapital = activeMembers.reduce(
      (sum, doc) => sum + ((doc.data().totalCapitalPoisha as number) || 0),
      0
    );

    let distributedSum = 0;
    activeMembers.forEach((doc, idx) => {
      const cap = (doc.data().totalCapitalPoisha as number) || 0;
      const share =
        idx === activeMembers.length - 1
          ? memberSharePoisha - distributedSum
          : Math.floor((memberSharePoisha * cap) / totalCapital);
      distributedSum += share;

      if (share > 0) {
        t.update(doc.ref, {
          totalProfitEarnedPoisha: FieldValue.increment(share),
          totalCapitalPoisha: FieldValue.increment(share),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    });

    const orgRef = db.collection("organizations").doc(caller.organizationId);
    t.set(
      orgRef,
      {
        reserveFundPoisha: FieldValue.increment(reserveFundPoisha),
        retainedEarningsPoisha: FieldValue.increment(reinvestmentPoisha),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    const distRef = db.collection("profit_distributions").doc();
    t.set(distRef, {
      organizationId: caller.organizationId,
      periodLabel,
      totalProfitPoisha,
      memberSharePercent,
      reserveFundPercent,
      reinvestmentPercent,
      memberSharePoisha,
      reserveFundPoisha,
      reinvestmentPoisha,
      recipientCount: activeMembers.length,
      executedBy: caller.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    const journalRef = db.collection("journal_entries").doc();
    t.set(journalRef, {
      organizationId: caller.organizationId,
      businessId: "",
      transactionId: distRef.id,
      voucherNumber: `PRF-${distRef.id.slice(0, 6).toUpperCase()}`,
      description: `মুনাফা বণ্টন (${periodLabel})`,
      entryType: "STANDARD",
      reversedEntryId: "",
      lines: [
        {
          accountId: "RETAINED_PROFIT_POOL",
          accountName: "বণ্টনযোগ্য নিট মুনাফা",
          accountType: "EQUITY",
          debitPoisha: totalProfitPoisha,
          creditPoisha: 0,
        },
        {
          accountId: "MEMBER_PROFIT_SHARE",
          accountName: "সদস্য মুনাফা শেয়ার",
          accountType: "EQUITY",
          debitPoisha: 0,
          creditPoisha: memberSharePoisha,
        },
        {
          accountId: "ORG_RESERVE_FUND",
          accountName: "সংগঠন রিজার্ভ ফান্ড",
          accountType: "EQUITY",
          debitPoisha: 0,
          creditPoisha: reserveFundPoisha,
        },
        {
          accountId: "ORG_REINVESTMENT",
          accountName: "ব্যবসায়িক পুনঃবিনিয়োগ",
          accountType: "EQUITY",
          debitPoisha: 0,
          creditPoisha: reinvestmentPoisha,
        },
      ],
      totalDebitPoisha: totalProfitPoisha,
      totalCreditPoisha: totalProfitPoisha,
      createdBy: caller.uid,
      approvedBy: caller.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(t, {
      organizationId: caller.organizationId,
      actorUid: caller.uid,
      actorName: caller.name,
      actorRole: caller.role,
      action: "PROFIT_DISTRIBUTION",
      targetCollection: "profit_distributions",
      targetId: distRef.id,
      details: `${periodLabel}: মোট ${totalProfitPoisha} পয়সা বণ্টন (${activeMembers.length} জন সদস্য)`,
    });
  });

  return { ok: true };
});

/**
 * 8. Super Admin Role & Permission Assignment
 */
export const assignUserRole = onCall(async (request) => {
  const caller = await requireRole(request.auth, ["super_admin"]);
  const targetUid = request.data?.targetUid as string;
  const role = request.data?.role as UserRole;
  const active = request.data?.active !== false;
  const assignedBusinessIds = (request.data?.assignedBusinessIds as string[]) || [];
  const memberId = (request.data?.memberId as string) || "";

  const validRoles: UserRole[] = [
    "super_admin",
    "admin",
    "committee",
    "accountant",
    "business_manager",
    "collector",
    "member",
  ];
  if (!targetUid || !validRoles.includes(role)) {
    throw new HttpsError("invalid-argument", "সঠিক ব্যবহারকারী আইডি ও রোল প্রদান করুন।");
  }
  if (targetUid === SUPER_ADMIN_UID && (role !== "super_admin" || !active)) {
    throw new HttpsError("failed-precondition", "মূল সুপার অ্যাডমিনের রোল পরিবর্তন বা নিষ্ক্রিয় করা যাবে না।");
  }

  await db.collection("users").doc(targetUid).set(
    {
      uid: targetUid,
      role,
      active,
      assignedBusinessIds,
      memberId,
      organizationId: caller.organizationId,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  await writeAuditLog(null, {
    organizationId: caller.organizationId,
    actorUid: caller.uid,
    actorName: caller.name,
    actorRole: caller.role,
    action: "ASSIGN_USER_ROLE",
    targetCollection: "users",
    targetId: targetUid,
    details: `রোল নির্ধারণ: ${role}, সক্রিয়: ${active}`,
  });

  return { ok: true };
});

/**
 * 9. FCM Push Notification on New Organization Notice
 */
export const onNoticeCreated = onDocumentCreated("notices/{noticeId}", async (event) => {
  const snap = event.data;
  if (!snap) return;
  const notice = snap.data();

  await admin.messaging().send({
    topic: "bondhon_notices",
    notification: {
      title: `বন্ধন নোটিশ: ${notice.title || "নতুন বিজ্ঞপ্তি"}`,
      body: ((notice.body as string) || "").slice(0, 180),
    },
    data: {
      noticeId: event.params.noticeId,
      priority: (notice.priority as string) || "NORMAL",
    },
  });

  await writeAuditLog(null, {
    organizationId: (notice.organizationId as string) || "bondhon_main",
    actorUid: (notice.publishedBy as string) || "system",
    actorName: (notice.publishedByName as string) || "অ্যাডমিন",
    actorRole: "admin",
    action: "PUBLISH_NOTICE",
    targetCollection: "notices",
    targetId: event.params.noticeId,
    details: `নোটিশ প্রকাশিত: ${notice.title || ""}`,
  });
});

/**
 * 10. Automatic Immutable Audit Triggers for Admin/Committee Writes
 */
export const auditMemberChanges = onDocumentWritten("members/{memberId}", async (event) => {
  const after = event.data?.after?.data();
  const before = event.data?.before?.data();
  const action = !before ? "CREATE_MEMBER" : "UPDATE_MEMBER";
  const data = after || before;
  if (!data) return;

  await writeAuditLog(null, {
    organizationId: (data.organizationId as string) || "bondhon_main",
    actorUid: "system_trigger",
    actorName: "সিস্টেম অডিট",
    actorRole: "system",
    action,
    targetCollection: "members",
    targetId: event.params.memberId,
    details: `সদস্য: ${data.fullName || ""} (${data.memberCode || ""})`,
  });
});

export const auditBusinessChanges = onDocumentWritten("businesses/{businessId}", async (event) => {
  const after = event.data?.after?.data();
  const before = event.data?.before?.data();
  const action = !before ? "CREATE_BUSINESS" : "UPDATE_BUSINESS";
  const data = after || before;
  if (!data) return;

  await writeAuditLog(null, {
    organizationId: (data.organizationId as string) || "bondhon_main",
    actorUid: "system_trigger",
    actorName: "সিস্টেম অডিট",
    actorRole: "system",
    action,
    targetCollection: "businesses",
    targetId: event.params.businessId,
    details: `ব্যবসা: ${data.name || ""}`,
  });
});
